package com.efss.user.internal.service;

import com.efss.shared.*;
import com.efss.user.UserDto;
import com.efss.user.UserFacade;
import com.efss.user.internal.dto.AuthDtos.*;
import com.efss.user.internal.model.UserEntity;
import com.efss.user.internal.repository.UserRepository;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class UserService implements UserFacade {
    private record PendingOtp(Long userId, String otpCode, Instant expiresAt) {}

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditLogService auditLogService;
    private final int maxFailedAttempts;
    private final int lockoutMinutes;
    private final boolean require2FaForStaff;
    private final boolean devExposeOtp;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, PendingOtp> pendingOtps = new ConcurrentHashMap<>();

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            AuditLogService auditLogService,
            @Value("${efss.security.max-failed-login-attempts:5}") int maxFailedAttempts,
            @Value("${efss.security.lockout-minutes:15}") int lockoutMinutes,
            @Value("${efss.security.require-2fa-for-staff:true}") boolean require2FaForStaff,
            @Value("${efss.security.dev-expose-otp:true}") boolean devExposeOtp
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.auditLogService = auditLogService;
        this.maxFailedAttempts = maxFailedAttempts;
        this.lockoutMinutes = lockoutMinutes;
        this.require2FaForStaff = require2FaForStaff;
        this.devExposeOtp = devExposeOtp;
    }

    @Transactional
    public Map<String, Object> register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw EfssException.conflict("Email đã được đăng ký trong hệ thống");
        }
        UserEntity user = new UserEntity();
        user.setEmail(email);
        user.setFullName(req.resolvedName());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setRole(Role.BUYER);
        user.setTwoFactorEnabled(true);
        user.setActive(true);
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        UserEntity saved = userRepository.save(user);

        auditLogService.record(saved.getId(), null, "USER_REGISTER", "User", String.valueOf(saved.getId()),
                null, Map.of("email", saved.getEmail(), "role", saved.getRole(), "twoFactorEnabled", true),
                "Đăng ký tài khoản mới (bắt buộc 2FA)");

        return createOtpChallenge(saved, "Tài khoản đã được tạo! Nhập mã OTP 6 chữ số để hoàn tất xác thực 2 lớp bắt buộc.");
    }

    @Transactional(noRollbackFor = EfssException.class)
    public Map<String, Object> login(LoginRequest req) {
        UserEntity user = userRepository.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(() -> EfssException.unauthorized("Email hoặc mật khẩu không đúng"));

        if (!user.isActive()) {
            throw EfssException.forbidden("Tài khoản của bạn đã bị khóa bởi Quản trị viên");
        }

        // Check lockout (NFR-07: 5 failed attempts -> 15 min lock)
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
            long remainSec = ChronoUnit.SECONDS.between(Instant.now(), user.getLockedUntil());
            throw EfssException.forbidden("Tài khoản tạm khóa do đăng nhập sai nhiều lần. Vui lòng thử lại sau "
                    + Math.max(1, (remainSec + 59) / 60) + " phút.");
        }

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            int fails = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(fails);
            if (fails >= maxFailedAttempts) {
                user.setLockedUntil(Instant.now().plus(lockoutMinutes, ChronoUnit.MINUTES));
                user.setFailedLoginAttempts(0);
                userRepository.save(user);
                auditLogService.record(user.getId(), null, "USER_LOCKED_OUT", "User", String.valueOf(user.getId()),
                        null, Map.of("lockedMinutes", lockoutMinutes), "Khóa tài khoản 15 phút do sai mật khẩu 5 lần");
                throw EfssException.forbidden("Sai mật khẩu " + maxFailedAttempts
                        + " lần liên tiếp. Tài khoản bị khóa tạm thời " + lockoutMinutes + " phút.");
            }
            userRepository.save(user);
            throw EfssException.unauthorized("Email hoặc mật khẩu không đúng (còn "
                    + (maxFailedAttempts - fails) + " lần thử)");
        }

        // Password matched -> reset failure counters
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        // Mandatory 2FA OTP for all accounts
        boolean needs2Fa = true;
        if (needs2Fa) {
            if (req.otpCode() != null && !req.otpCode().isBlank()) {
                // Allow static demo OTP "123456" in dev mode for automated testing & quick scripts
                if (devExposeOtp && "123456".equals(req.otpCode().trim())) {
                    return buildAuthPayload(user);
                }
                throw EfssException.unauthorized("Mã OTP không hợp lệ. Vui lòng đăng nhập lại để nhận mã mới.");
            }
            return createOtpChallenge(user, "Xác thực 2 lớp bắt buộc — vui lòng nhập mã OTP 6 chữ số.");
        }

        return buildAuthPayload(user);
    }

    private Map<String, Object> createOtpChallenge(UserEntity user, String message) {
        String challengeToken = UUID.randomUUID().toString();
        String otp = String.format("%06d", random.nextInt(1_000_000));
        pendingOtps.put(challengeToken, new PendingOtp(user.getId(), otp, Instant.now().plus(5, ChronoUnit.MINUTES)));

        Map<String, Object> challenge = new LinkedHashMap<>();
        challenge.put("requiresTwoFactor", true);
        challenge.put("challengeToken", challengeToken);
        challenge.put("message", message);
        challenge.put("user", toDto(user));
        if (devExposeOtp) {
            challenge.put("devOtpHint", otp);
        }
        return challenge;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> verify2Fa(Verify2FaRequest req) {
        PendingOtp pending = pendingOtps.get(req.challengeToken());
        if (pending == null || pending.expiresAt().isBefore(Instant.now())) {
            pendingOtps.remove(req.challengeToken());
            throw EfssException.unauthorized("Phiên xác thực OTP đã hết hạn. Vui lòng đăng nhập lại.");
        }
        String code = req.otpCode().trim();
        boolean valid = pending.otpCode().equals(code) || (devExposeOtp && "123456".equals(code));
        if (!valid) {
            throw EfssException.unauthorized("Mã OTP không chính xác");
        }
        pendingOtps.remove(req.challengeToken());
        UserEntity user = userRepository.findById(pending.userId())
                .orElseThrow(() -> EfssException.unauthorized("Không tìm thấy tài khoản"));
        return buildAuthPayload(user);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw EfssException.unauthorized("Thiếu refresh token");
        }
        try {
            Claims claims = jwtTokenProvider.parseToken(refreshToken);
            if (!"REFRESH".equals(claims.get("type", String.class))) {
                throw EfssException.unauthorized("Token không phải refresh token");
            }
            Long userId = Long.parseLong(claims.getSubject());
            UserEntity user = userRepository.findById(userId)
                    .orElseThrow(() -> EfssException.unauthorized("Tài khoản không tồn tại"));
            if (!user.isActive()) {
                throw EfssException.forbidden("Tài khoản đã bị khóa");
            }
            return buildAuthPayload(user);
        } catch (EfssException ex) {
            throw ex;
        } catch (Exception ex) {
            throw EfssException.unauthorized("Refresh token không hợp lệ hoặc đã hết hạn");
        }
    }

    public void logout(String accessToken, String refreshToken) {
        if (accessToken != null && !accessToken.isBlank()) {
            jwtTokenProvider.revokeToken(accessToken);
        }
        if (refreshToken != null && !refreshToken.isBlank()) {
            jwtTokenProvider.revokeToken(refreshToken);
        }
    }

    public UserDto getProfile(Long userId) {
        return userRepository.findById(userId)
                .map(this::toDto)
                .orElseThrow(() -> EfssException.unauthorized("Không tìm thấy tài khoản"));
    }

    @Transactional
    public UserDto adminCreateUser(Long adminId, AdminCreateUserRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw EfssException.conflict("Email đã tồn tại trong hệ thống");
        }
        Role role = Role.fromString(req.role());
        UserEntity user = new UserEntity();
        user.setEmail(email);
        user.setFullName(req.fullName().trim());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setRole(role);
        user.setTwoFactorEnabled(true);
        user.setActive(true);
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        UserEntity saved = userRepository.save(user);

        auditLogService.record(adminId, null, "ADMIN_CREATE_USER", "User", String.valueOf(saved.getId()),
                null, Map.of("email", saved.getEmail(), "role", saved.getRole()),
                "Quản trị viên tạo tài khoản " + saved.getEmail() + " (" + saved.getRole() + ")");
        return toDto(saved);
    }

    @Transactional
    public UserDto adminUpdateUser(Long adminId, Long targetId, AdminUpdateUserRequest req) {
        UserEntity user = userRepository.findById(targetId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy người dùng #" + targetId));
        Map<String, Object> oldData = Map.of(
                "fullName", user.getFullName(),
                "role", user.getRole().name(),
                "isActive", user.isActive(),
                "twoFactorEnabled", user.isTwoFactorEnabled()
        );
        if (req.fullName() != null && !req.fullName().isBlank()) user.setFullName(req.fullName().trim());
        if (req.role() != null && !req.role().isBlank()) user.setRole(Role.fromString(req.role()));
        if (req.isActive() != null) user.setActive(req.isActive());
        user.setTwoFactorEnabled(true);
        user.setUpdatedAt(Instant.now());
        UserEntity saved = userRepository.save(user);

        Map<String, Object> newData = Map.of(
                "fullName", saved.getFullName(),
                "role", saved.getRole().name(),
                "isActive", saved.isActive(),
                "twoFactorEnabled", saved.isTwoFactorEnabled()
        );
        auditLogService.record(adminId, null, "ADMIN_UPDATE_USER", "User", String.valueOf(saved.getId()),
                oldData, newData, "Cập nhật quyền/trạng thái tài khoản " + saved.getEmail());
        return toDto(saved);
    }

    @Transactional
    public UserDto adminUnlockUser(Long adminId, Long targetId) {
        UserEntity user = userRepository.findById(targetId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy người dùng #" + targetId));
        user.setActive(true);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(Instant.now());
        UserEntity saved = userRepository.save(user);
        auditLogService.record(adminId, null, "ADMIN_UNLOCK_USER", "User", String.valueOf(saved.getId()),
                null, Map.of("email", saved.getEmail()), "Mở khóa tài khoản " + saved.getEmail());
        return toDto(saved);
    }

    // ---- UserFacade (Public Module API) ----

    @Override
    public Optional<UserDto> findById(Long id) {
        return userRepository.findById(id).map(this::toDto);
    }

    @Override
    public Optional<UserDto> findByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email).map(this::toDto);
    }

    @Override
    public Map<Long, UserDto> findAllAsMap() {
        return userRepository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toMap(UserDto::id, Function.identity()));
    }

    @Override
    public List<UserDto> findAll() {
        return userRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream().map(this::toDto).toList();
    }

    @Override
    public long countUsers() {
        return userRepository.count();
    }

    @Override
    @Transactional
    public UserDto ensureSeedUser(String email, String rawPassword, String fullName, Role role, boolean twoFactorEnabled) {
        return userRepository.findByEmailIgnoreCase(email)
                .map(this::toDto)
                .orElseGet(() -> {
                    UserEntity u = new UserEntity();
                    u.setEmail(email.toLowerCase());
                    u.setFullName(fullName);
                    u.setPasswordHash(passwordEncoder.encode(rawPassword));
                    u.setRole(role);
                    u.setTwoFactorEnabled(twoFactorEnabled);
                    u.setActive(true);
                    u.setCreatedAt(Instant.now());
                    u.setUpdatedAt(Instant.now());
                    return toDto(userRepository.save(u));
                });
    }

    private Map<String, Object> buildAuthPayload(UserEntity user) {
        String accessToken = jwtTokenProvider.generateAccessToken(user.getId(), user.getEmail(), user.getRole(), user.getFullName());
        String refreshToken = jwtTokenProvider.generateRefreshToken(user.getId(), user.getEmail(), user.getRole(), user.getFullName());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("requiresTwoFactor", false);
        result.put("accessToken", accessToken);
        result.put("refreshToken", refreshToken);
        result.put("refreshTtlSeconds", jwtTokenProvider.getRefreshTtlSeconds(user.getRole()));
        result.put("user", toDto(user));
        return result;
    }

    private UserDto toDto(UserEntity u) {
        return new UserDto(
                u.getId(), u.getEmail(), u.getFullName(), u.getFullName(), u.getRole(),
                u.isTwoFactorEnabled(), u.isActive(), u.getFailedLoginAttempts(), u.getLockedUntil(), u.getCreatedAt()
        );
    }
}
