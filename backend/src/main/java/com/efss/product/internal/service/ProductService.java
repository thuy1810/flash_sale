package com.efss.product.internal.service;

import com.efss.product.ProductDto;
import com.efss.product.ProductFacade;
import com.efss.product.internal.dto.ProductRequests.*;
import com.efss.product.internal.model.ProductEntity;
import com.efss.product.internal.repository.ProductRepository;
import com.efss.shared.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProductService implements ProductFacade {
    private final ProductRepository repository;
    private final AuditLogService auditLogService;
    private final CacheService cacheService;
    private final ObjectMapper objectMapper;

    public ProductService(
            ProductRepository repository,
            AuditLogService auditLogService,
            CacheService cacheService,
            ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.auditLogService = auditLogService;
        this.cacheService = cacheService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ProductDto createProduct(EfssPrincipal actor, CreateProductRequest req) {
        BigDecimal orig = req.originalPrice() != null ? req.originalPrice() : req.price();
        if (orig == null || orig.compareTo(BigDecimal.valueOf(1000)) < 0) {
            throw EfssException.badRequest("Giá gốc sản phẩm phải tối thiểu 1.000đ");
        }
        BigDecimal floor = req.safetyFloorPrice() != null
                ? req.safetyFloorPrice()
                : orig.multiply(new BigDecimal("0.50")).setScale(0, RoundingMode.HALF_UP);
        if (floor.compareTo(BigDecimal.ZERO) < 0 || floor.compareTo(orig) > 0) {
            throw EfssException.badRequest("Giá sàn an toàn phải nằm trong khoảng [0, giá gốc]");
        }
        if (req.safetyFloorPrice() != null && actor.role() != Role.ADMIN) {
            throw EfssException.forbidden("Chỉ Quản trị viên (ADMIN) mới được cài đặt giá sàn an toàn chống bán lỗ");
        }

        String sku = (req.skuCode() != null && !req.skuCode().isBlank())
                ? req.skuCode().trim().toUpperCase()
                : "SKU-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        if (repository.findBySkuCodeIgnoreCase(sku).isPresent()) {
            throw EfssException.conflict("Mã SKU " + sku + " đã tồn tại");
        }

        ProductEntity entity = new ProductEntity();
        entity.setSkuCode(sku);
        entity.setProductName(req.name().trim());
        entity.setCategoryCode(req.category().trim());
        entity.setBrand(req.brand().trim());
        entity.setSupplierCode(req.supplierCode() != null && !req.supplierCode().isBlank()
                ? req.supplierCode().trim().toUpperCase() : "SUP-" + req.brand().trim().toUpperCase());
        entity.setSupplierName(req.supplierName() != null && !req.supplierName().isBlank()
                ? req.supplierName().trim() : req.brand().trim() + " Vietnam Official");
        entity.setOriginalPrice(orig);
        entity.setSafetyFloorPrice(floor);
        entity.setMasterStock(req.totalStock());
        entity.setImageUrl(req.imageUrl() != null && !req.imageUrl().isBlank()
                ? req.imageUrl().trim() : "/images/products/phone-iphone.jpg");
        entity.setDescription(req.description() != null ? req.description().trim() : "Sản phẩm chính hãng tại EFSS.");
        entity.setSpecsJson(serializeSpecs(req.specs()));
        entity.setBadge(req.badge() != null && !req.badge().isBlank() ? req.badge().trim() : "MỚI");
        entity.setActive(true);
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());

        ProductEntity saved = repository.save(entity);
        cacheService.evictByPrefix("products:");
        auditLogService.record(actor.userId(), null, "ADMIN_CREATE_PRODUCT", "Product", String.valueOf(saved.getId()),
                null, Map.of("sku", saved.getSkuCode(), "name", saved.getProductName(), "originalPrice", saved.getOriginalPrice(), "masterStock", saved.getMasterStock()),
                "Thêm sản phẩm mới " + saved.getProductName());
        return toDto(saved);
    }

    @Transactional
    public ProductDto updateProduct(EfssPrincipal actor, Long id, UpdateProductRequest req) {
        ProductEntity entity = repository.findById(id)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy sản phẩm #" + id));
        if (req.safetyFloorPrice() != null && actor.role() != Role.ADMIN) {
            throw EfssException.forbidden("Chỉ Quản trị viên (ADMIN) mới được thay đổi mức giá sàn an toàn");
        }

        Map<String, Object> oldData = Map.of(
                "name", entity.getProductName(),
                "originalPrice", entity.getOriginalPrice(),
                "safetyFloorPrice", entity.getSafetyFloorPrice(),
                "isActive", entity.isActive()
        );

        if (req.name() != null && !req.name().isBlank()) entity.setProductName(req.name().trim());
        if (req.category() != null && !req.category().isBlank()) entity.setCategoryCode(req.category().trim());
        if (req.brand() != null && !req.brand().isBlank()) entity.setBrand(req.brand().trim());
        if (req.supplierCode() != null && !req.supplierCode().isBlank()) entity.setSupplierCode(req.supplierCode().trim().toUpperCase());
        if (req.supplierName() != null && !req.supplierName().isBlank()) entity.setSupplierName(req.supplierName().trim());
        if (req.originalPrice() != null) entity.setOriginalPrice(req.originalPrice());
        if (req.safetyFloorPrice() != null) entity.setSafetyFloorPrice(req.safetyFloorPrice());
        if (entity.getSafetyFloorPrice().compareTo(entity.getOriginalPrice()) > 0) {
            throw EfssException.badRequest("Giá sàn an toàn không được lớn hơn giá gốc");
        }
        if (req.imageUrl() != null && !req.imageUrl().isBlank()) entity.setImageUrl(req.imageUrl().trim());
        if (req.description() != null) entity.setDescription(req.description());
        if (req.specs() != null) entity.setSpecsJson(serializeSpecs(req.specs()));
        if (req.badge() != null) entity.setBadge(req.badge());
        if (req.isActive() != null) entity.setActive(req.isActive());
        entity.setUpdatedAt(Instant.now());

        ProductEntity saved = repository.save(entity);
        cacheService.evictByPrefix("products:");
        Map<String, Object> newData = Map.of(
                "name", saved.getProductName(),
                "originalPrice", saved.getOriginalPrice(),
                "safetyFloorPrice", saved.getSafetyFloorPrice(),
                "isActive", saved.isActive()
        );
        auditLogService.record(actor.userId(), null, "ADMIN_UPDATE_PRODUCT", "Product", String.valueOf(saved.getId()),
                oldData, newData, "Cập nhật thông tin sản phẩm #" + saved.getId());
        return toDto(saved);
    }

    @Transactional
    public void softDeleteProduct(EfssPrincipal actor, Long id) {
        ProductEntity entity = repository.findById(id)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy sản phẩm #" + id));
        entity.setActive(false);
        entity.setUpdatedAt(Instant.now());
        repository.save(entity);
        cacheService.evictByPrefix("products:");
        auditLogService.record(actor.userId(), null, "ADMIN_DELETE_PRODUCT", "Product", String.valueOf(id),
                Map.of("isActive", true), Map.of("isActive", false), "Ngừng kinh doanh sản phẩm #" + id);
    }

    // ---- ProductFacade (Public API) ----

    @Override
    public Optional<ProductDto> findById(Long id) {
        return repository.findById(id).map(this::toDto);
    }

    @Override
    public Optional<ProductDto> findBySkuCode(String skuCode) {
        return repository.findBySkuCodeIgnoreCase(skuCode).map(this::toDto);
    }

    @Override
    public List<ProductDto> findAll() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream().filter(ProductEntity::isActive).map(this::toDto).toList();
    }

    @Override
    public List<ProductDto> findByCategory(String category) {
        return repository.findByCategoryCodeIgnoreCaseAndIsActiveTrue(category)
                .stream().map(this::toDto).toList();
    }

    @Override
    public Map<Long, ProductDto> findAllAsMap() {
        return repository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toMap(ProductDto::id, Function.identity()));
    }

    @Override
    public long countProducts() {
        return repository.count();
    }

    @Override
    @Transactional
    public ProductDto adjustMasterStock(Long adminUserId, Long productId, int delta) {
        ProductEntity entity = repository.findByIdForUpdate(productId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy sản phẩm #" + productId));
        int oldStock = entity.getMasterStock();
        int next = oldStock + delta;
        if (next < 0) {
            throw EfssException.badRequest("Tồn kho tổng không đủ để điều chỉnh");
        }
        entity.setMasterStock(next);
        entity.setUpdatedAt(Instant.now());
        ProductEntity saved = repository.save(entity);
        cacheService.evictByPrefix("products:");
        auditLogService.record(adminUserId, null, "ADMIN_RESTOCK_MASTER", "Product", String.valueOf(productId),
                Map.of("masterStock", oldStock), Map.of("masterStock", next),
                "Điều chỉnh tồn kho gốc +" + delta + " cho " + saved.getProductName());
        return toDto(saved);
    }

    @Override
    @Transactional
    public ProductDto ensureSeedProduct(
            String skuCode, String name, String category, String brand,
            String supplierCode, String supplierName,
            BigDecimal originalPrice, BigDecimal safetyFloorPrice, int masterStock,
            String imageUrl, String description, Map<String, String> specs,
            BigDecimal rating, int reviewCount, String badge
    ) {
        return repository.findBySkuCodeIgnoreCase(skuCode)
                .map(this::toDto)
                .orElseGet(() -> {
                    ProductEntity e = new ProductEntity();
                    e.setSkuCode(skuCode);
                    e.setProductName(name);
                    e.setCategoryCode(category);
                    e.setBrand(brand);
                    e.setSupplierCode(supplierCode);
                    e.setSupplierName(supplierName);
                    e.setOriginalPrice(originalPrice);
                    e.setSafetyFloorPrice(safetyFloorPrice);
                    e.setMasterStock(masterStock);
                    e.setImageUrl(imageUrl);
                    e.setDescription(description);
                    e.setSpecsJson(serializeSpecs(specs));
                    e.setRating(rating);
                    e.setReviewCount(reviewCount);
                    e.setBadge(badge);
                    e.setActive(true);
                    e.setCreatedAt(Instant.now());
                    e.setUpdatedAt(Instant.now());
                    return toDto(repository.save(e));
                });
    }

    private ProductDto toDto(ProductEntity e) {
        return new ProductDto(
                e.getId(), e.getSkuCode(), e.getProductName(), e.getCategoryCode(), e.getBrand(),
                e.getSupplierCode(), e.getSupplierName(), e.getOriginalPrice(), e.getSafetyFloorPrice(),
                e.getMasterStock(), e.getImageUrl(), e.getDescription(), deserializeSpecs(e.getSpecsJson()),
                e.getRating(), e.getReviewCount(), e.getBadge(), e.isActive(), e.getCreatedAt(), e.getUpdatedAt()
        );
    }

    private String serializeSpecs(Map<String, String> specs) {
        if (specs == null) return null;
        try {
            return objectMapper.writeValueAsString(specs);
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, String> deserializeSpecs(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }
}
