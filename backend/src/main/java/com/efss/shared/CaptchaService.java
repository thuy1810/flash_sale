package com.efss.shared;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CaptchaService {
    private final String secret;
    private final SecureRandom random = new SecureRandom();
    private final Set<String> usedTokens = ConcurrentHashMap.newKeySet();

    public CaptchaService(@Value("${efss.jwt.secret}") String secret) {
        this.secret = secret;
    }

    public Map<String, Object> generateChallenge() {
        int a = 2 + random.nextInt(15);
        int b = 1 + random.nextInt(12);
        int answer = a + b;
        long exp = Instant.now().plusSeconds(180).getEpochSecond();
        String nonce = Long.toHexString(random.nextLong());
        String payload = answer + ":" + exp + ":" + nonce;
        String sig = hmac(payload);
        String token = Base64.getUrlEncoder().withoutPadding()
                .encodeToString((payload + ":" + sig).getBytes(StandardCharsets.UTF_8));
        return Map.of(
                "captchaToken", token,
                "question", a + " + " + b + " = ?",
                "expiresInSeconds", 180
        );
    }

    public boolean verify(String token, String userAnswer) {
        if (token == null || token.isBlank() || userAnswer == null || userAnswer.isBlank()) {
            return false;
        }
        if (usedTokens.contains(token)) {
            return false;
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":");
            if (parts.length != 4) return false;
            String expectedAnswer = parts[0];
            long exp = Long.parseLong(parts[1]);
            String nonce = parts[2];
            String sig = parts[3];
            if (Instant.now().getEpochSecond() > exp) return false;
            String expectedSig = hmac(expectedAnswer + ":" + exp + ":" + nonce);
            if (!expectedSig.equals(sig)) return false;
            if (!expectedAnswer.equals(userAnswer.trim())) return false;
            usedTokens.add(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String hmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC error", e);
        }
    }
}
