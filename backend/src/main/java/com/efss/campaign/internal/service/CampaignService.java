package com.efss.campaign.internal.service;

import com.efss.campaign.CampaignDto;
import com.efss.campaign.CampaignFacade;
import com.efss.campaign.CampaignItemView;
import com.efss.campaign.internal.dto.CampaignRequests.*;
import com.efss.campaign.internal.model.CampaignItemEntity;
import com.efss.campaign.internal.model.FlashSaleCampaignEntity;
import com.efss.campaign.internal.repository.CampaignItemRepository;
import com.efss.campaign.internal.repository.FlashSaleCampaignRepository;
import com.efss.inventory.InventoryDto;
import com.efss.inventory.InventoryFacade;
import com.efss.product.ProductDto;
import com.efss.product.ProductFacade;
import com.efss.shared.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CampaignService implements CampaignFacade {
    private static final Logger log = LoggerFactory.getLogger(CampaignService.class);

    private final FlashSaleCampaignRepository campaignRepo;
    private final CampaignItemRepository itemRepo;
    private final ProductFacade productFacade;
    private final InventoryFacade inventoryFacade;
    private final AuditLogService auditLogService;
    private final OutboxService outboxService;
    private final CacheService cacheService;
    private final DistributedLockService lockService;

    public CampaignService(
            FlashSaleCampaignRepository campaignRepo,
            CampaignItemRepository itemRepo,
            ProductFacade productFacade,
            InventoryFacade inventoryFacade,
            AuditLogService auditLogService,
            OutboxService outboxService,
            CacheService cacheService,
            DistributedLockService lockService
    ) {
        this.campaignRepo = campaignRepo;
        this.itemRepo = itemRepo;
        this.productFacade = productFacade;
        this.inventoryFacade = inventoryFacade;
        this.auditLogService = auditLogService;
        this.outboxService = outboxService;
        this.cacheService = cacheService;
        this.lockService = lockService;
    }

    /**
     * BR-01 & NFR-24: Validate campaign start/end against server time.
     */
    @Transactional
    public CampaignDto createCampaign(Long actorId, CreateCampaignRequest req) {
        Instant now = Instant.now();
        if (req.startAt().isBefore(now.minusSeconds(60))) {
            throw EfssException.badRequest("BR_01_INVALID_TIME",
                    "Không thể tạo chiến dịch với thời điểm bắt đầu trong quá khứ.");
        }
        if (!req.endAt().isAfter(req.startAt())) {
            throw EfssException.badRequest("BR_01_INVALID_TIME",
                    "Thời điểm kết thúc phải lớn hơn thời điểm bắt đầu.");
        }

        String slug = (req.slug() != null && !req.slug().isBlank())
                ? req.slug().trim().toLowerCase().replaceAll("[^a-z0-9-]+", "-")
                : "flash-sale-" + now.toEpochMilli();
        if (campaignRepo.findBySlug(slug).isPresent()) {
            throw EfssException.conflict("Đường dẫn (slug) chiến dịch '" + slug + "' đã tồn tại.");
        }

        FlashSaleCampaignEntity c = new FlashSaleCampaignEntity();
        c.setCampaignName(req.campaignName().trim());
        c.setSlug(slug);
        c.setStartAt(req.startAt());
        c.setEndAt(req.endAt());
        c.setStatus(req.startAt().isAfter(now) ? "UPCOMING" : "ACTIVE");
        c.setCombinable(Boolean.TRUE.equals(req.isCombinable()));
        c.setBannerDesktopUrl(req.bannerDesktopUrl() != null ? req.bannerDesktopUrl() : "/images/hero-banner-1.jpg");
        c.setBannerMobileUrl(req.bannerMobileUrl() != null ? req.bannerMobileUrl() : "/images/hero-banner-1.jpg");
        c.setCreatedBy(actorId);
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        FlashSaleCampaignEntity saved = campaignRepo.save(c);

        auditLogService.record(actorId, saved.getId(), "CAMPAIGN_CREATE", "Campaign", String.valueOf(saved.getId()),
                null, Map.of("name", saved.getCampaignName(), "startAt", saved.getStartAt(), "endAt", saved.getEndAt(), "status", saved.getStatus()),
                "Tạo chiến dịch Flash Sale '" + saved.getCampaignName() + "'");
        emitCampaignUpdated(saved);
        return toCampaignDto(saved);
    }

    @Transactional
    public CampaignDto updateCampaign(Long actorId, Long id, UpdateCampaignRequest req) {
        FlashSaleCampaignEntity c = campaignRepo.findById(id)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy chiến dịch #" + id));
        if ("ENDED".equals(c.getStatus()) || "CANCELLED".equals(c.getStatus())) {
            throw EfssException.badRequest("Không thể chỉnh sửa chiến dịch ở trạng thái " + c.getStatus());
        }
        Map<String, Object> oldData = Map.of("name", c.getCampaignName(), "startAt", c.getStartAt(), "endAt", c.getEndAt());

        if (req.campaignName() != null && !req.campaignName().isBlank()) c.setCampaignName(req.campaignName().trim());
        if (req.startAt() != null) c.setStartAt(req.startAt());
        if (req.endAt() != null) c.setEndAt(req.endAt());
        if (!c.getEndAt().isAfter(c.getStartAt())) {
            throw EfssException.badRequest("BR_01_INVALID_TIME", "Thời điểm kết thúc phải lớn hơn thời điểm bắt đầu.");
        }
        if (req.isCombinable() != null) c.setCombinable(req.isCombinable());
        if (req.bannerDesktopUrl() != null) c.setBannerDesktopUrl(req.bannerDesktopUrl());
        if (req.bannerMobileUrl() != null) c.setBannerMobileUrl(req.bannerMobileUrl());
        c.setUpdatedAt(Instant.now());

        FlashSaleCampaignEntity saved = campaignRepo.save(c);
        auditLogService.record(actorId, saved.getId(), "CAMPAIGN_UPDATE", "Campaign", String.valueOf(saved.getId()),
                oldData, Map.of("name", saved.getCampaignName(), "startAt", saved.getStartAt(), "endAt", saved.getEndAt()),
                "Cập nhật thông tin chiến dịch #" + saved.getId());
        emitCampaignUpdated(saved);
        return toCampaignDto(saved);
    }

    /**
     * Table 3.5 (Page 49): Gia hạn chiến dịch.
     */
    @Transactional
    public CampaignDto extendCampaign(Long actorId, Long id, ExtendCampaignRequest req) {
        FlashSaleCampaignEntity c = campaignRepo.findById(id)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy chiến dịch #" + id));
        if ("CANCELLED".equals(c.getStatus())) {
            throw EfssException.badRequest("Không thể gia hạn chiến dịch đã bị hủy.");
        }
        if (!req.newEndAt().isAfter(c.getEndAt()) || !req.newEndAt().isAfter(Instant.now())) {
            throw EfssException.badRequest("Thời điểm kết thúc mới phải lớn hơn thời điểm kết thúc hiện tại và lớn hơn giờ máy chủ.");
        }
        Instant oldEnd = c.getEndAt();
        c.setEndAt(req.newEndAt());
        if ("ENDED".equals(c.getStatus())) {
            c.setStatus("ACTIVE");
        }
        c.setUpdatedAt(Instant.now());
        FlashSaleCampaignEntity saved = campaignRepo.save(c);
        auditLogService.record(actorId, saved.getId(), "CAMPAIGN_EXTEND", "Campaign", String.valueOf(saved.getId()),
                Map.of("endAt", oldEnd), Map.of("endAt", saved.getEndAt()),
                "Gia hạn chiến dịch: " + (req.reason() != null ? req.reason() : "Mở rộng khung giờ Flash Sale"));
        emitCampaignUpdated(saved);
        return toCampaignDto(saved);
    }

    /**
     * Table 3.5 (Page 49): Hủy khẩn cấp chiến dịch.
     */
    @Transactional
    public CampaignDto emergencyCancelCampaign(Long actorId, Long id, CancelCampaignRequest req) {
        FlashSaleCampaignEntity c = campaignRepo.findById(id)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy chiến dịch #" + id));
        String oldStatus = c.getStatus();
        c.setStatus("CANCELLED");
        c.setUpdatedAt(Instant.now());
        FlashSaleCampaignEntity saved = campaignRepo.save(c);
        auditLogService.record(actorId, saved.getId(), "CAMPAIGN_EMERGENCY_CANCEL", "Campaign", String.valueOf(saved.getId()),
                Map.of("status", oldStatus), Map.of("status", "CANCELLED"),
                "Hủy khẩn cấp chiến dịch: " + (req != null && req.reason() != null ? req.reason() : "Yêu cầu vận hành"));
        emitCampaignUpdated(saved);
        return toCampaignDto(saved);
    }

    /**
     * Add single product to campaign with full BR-02, BR-03, BR-05, safetyFloorPrice checks.
     */
    @Transactional
    public CampaignItemView addCampaignItem(Long actorId, Long campaignId, AddCampaignItemRequest req) {
        FlashSaleCampaignEntity campaign = campaignRepo.findById(campaignId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy chiến dịch #" + campaignId));
        ProductDto product = productFacade.findById(req.productId())
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy sản phẩm #" + req.productId()));

        validateItemPricingAndStock(product, req.salePrice(), req.allocatedQty(), req.maxQtyPerUser());

        if (itemRepo.findByCampaignIdAndProductId(campaignId, req.productId()).isPresent()) {
            throw EfssException.conflict("Sản phẩm '" + product.name() + "' đã có trong chiến dịch này.");
        }

        CampaignItemEntity item = new CampaignItemEntity();
        item.setCampaignId(campaignId);
        item.setProductId(product.id());
        item.setSkuCode(product.skuCode());
        item.setOriginalPrice(product.originalPrice());
        item.setFloorPrice(product.safetyFloorPrice());
        item.setDiscountType("FIXED_PRICE");
        item.setDiscountValue(product.originalPrice().subtract(req.salePrice()));
        item.setSalePrice(req.salePrice());
        item.setMaxQtyPerUser(req.maxQtyPerUser());
        item.setCreatedAt(Instant.now());
        item.setUpdatedAt(Instant.now());
        CampaignItemEntity saved = itemRepo.save(item);

        InventoryDto inv = inventoryFacade.initInventory(saved.getId(), req.allocatedQty(), 0);
        auditLogService.record(actorId, campaignId, "CAMPAIGN_ADD_ITEM", "CampaignItem", String.valueOf(saved.getId()),
                null, Map.of("productId", product.id(), "salePrice", saved.getSalePrice(), "allocatedQty", req.allocatedQty(), "maxQtyPerUser", req.maxQtyPerUser()),
                "Thêm sản phẩm '" + product.name() + "' vào chiến dịch '" + campaign.getCampaignName() + "'");
        emitCampaignUpdated(campaign);
        return toItemView(campaign, saved, product, inv);
    }

    /**
     * Table 3.5 (Page 49): Thêm hàng loạt sản phẩm theo danh mục.
     */
    @Transactional
    public Map<String, Object> addItemsByCategory(Long actorId, Long campaignId, AddByCategoryRequest req) {
        FlashSaleCampaignEntity campaign = campaignRepo.findById(campaignId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy chiến dịch #" + campaignId));
        List<ProductDto> products = productFacade.findByCategory(req.category());
        if (products.isEmpty()) {
            throw EfssException.notFound("Không có sản phẩm nào trong danh mục '" + req.category() + "'");
        }
        int added = 0;
        List<String> skipped = new ArrayList<>();
        BigDecimal factor = BigDecimal.ONE.subtract(BigDecimal.valueOf(req.discountPercent()).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));

        for (ProductDto p : products) {
            if (itemRepo.findByCampaignIdAndProductId(campaignId, p.id()).isPresent()) {
                skipped.add(p.skuCode() + " (đã tồn tại)");
                continue;
            }
            BigDecimal salePrice = p.originalPrice().multiply(factor).setScale(0, RoundingMode.HALF_UP);
            if (salePrice.compareTo(p.safetyFloorPrice()) < 0) {
                salePrice = p.safetyFloorPrice();
            }
            if (salePrice.compareTo(p.originalPrice()) >= 0 || req.allocatedQty() > p.masterStock()) {
                skipped.add(p.skuCode() + " (vi phạm giá sàn/tồn kho)");
                continue;
            }
            addCampaignItem(actorId, campaignId, new AddCampaignItemRequest(p.id(), salePrice, req.allocatedQty(), req.maxQtyPerUser()));
            added++;
        }
        return Map.of("campaignId", campaignId, "addedCount", added, "skipped", skipped);
    }

    /**
     * Table 3.5 (Page 49): Nhập sản phẩm vào chiến dịch từ tệp Excel (.xlsx).
     * Expected columns: sku_code | sale_price | allocated_qty | max_qty_per_user
     */
    @Transactional
    public Map<String, Object> importItemsFromExcel(Long actorId, Long campaignId, MultipartFile file) {
        campaignRepo.findById(campaignId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy chiến dịch #" + campaignId));
        int imported = 0;
        List<String> errors = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(file.getInputStream())) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter();
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                String sku = fmt.formatCellValue(row.getCell(0)).trim();
                if (sku.isBlank()) continue;
                try {
                    BigDecimal salePrice = new BigDecimal(fmt.formatCellValue(row.getCell(1)).trim().replace(",", ""));
                    int alloc = Integer.parseInt(fmt.formatCellValue(row.getCell(2)).trim());
                    int maxQty = Integer.parseInt(fmt.formatCellValue(row.getCell(3)).trim());
                    ProductDto product = productFacade.findBySkuCode(sku)
                            .orElseThrow(() -> EfssException.notFound("Không tìm thấy SKU " + sku));
                    addCampaignItem(actorId, campaignId, new AddCampaignItemRequest(product.id(), salePrice, alloc, maxQty));
                    imported++;
                } catch (Exception ex) {
                    errors.add("Dòng " + (r + 1) + " (" + sku + "): " + ex.getMessage());
                }
            }
        } catch (Exception e) {
            throw EfssException.badRequest("Không thể đọc tệp Excel (.xlsx): " + e.getMessage());
        }
        return Map.of("campaignId", campaignId, "importedCount", imported, "errors", errors);
    }

    @Transactional
    public CampaignItemView updateCampaignItem(Long actorId, Long campaignId, Long itemId, UpdateCampaignItemRequest req) {
        FlashSaleCampaignEntity campaign = campaignRepo.findById(campaignId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy chiến dịch #" + campaignId));
        CampaignItemEntity item = itemRepo.findById(itemId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy mặt hàng chiến dịch #" + itemId));
        if (!item.getCampaignId().equals(campaignId)) {
            throw EfssException.badRequest("Mặt hàng không thuộc chiến dịch #" + campaignId);
        }
        ProductDto product = productFacade.findById(item.getProductId())
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy sản phẩm #" + item.getProductId()));

        Map<String, Object> oldData = Map.of(
                "salePrice", item.getSalePrice(),
                "maxQtyPerUser", item.getMaxQtyPerUser()
        );

        if (req.salePrice() != null) {
            if (req.salePrice().compareTo(product.originalPrice()) >= 0) {
                throw EfssException.badRequest("BR_02_INVALID_PRICE", "Giá khuyến mãi phải nhỏ hơn giá gốc.");
            }
            if (req.salePrice().compareTo(product.safetyFloorPrice()) < 0) {
                throw EfssException.badRequest("SAFETY_FLOOR_VIOLATION",
                        "Giá khuyến mãi (" + req.salePrice() + ") thấp hơn giá sàn an toàn (" + product.safetyFloorPrice() + ").");
            }
            item.setSalePrice(req.salePrice());
            item.setDiscountValue(product.originalPrice().subtract(req.salePrice()));
        }
        if (req.maxQtyPerUser() != null) {
            if (req.maxQtyPerUser() < 1) throw EfssException.badRequest("Giới hạn mua phải >= 1");
            item.setMaxQtyPerUser(req.maxQtyPerUser());
        }
        item.setUpdatedAt(Instant.now());
        CampaignItemEntity saved = itemRepo.save(item);

        InventoryDto inv;
        if (req.allocatedQty() != null) {
            if (req.allocatedQty() > product.masterStock()) {
                throw EfssException.badRequest("BR_03_EXCEEDS_MASTER",
                        "Số lượng phân bổ (" + req.allocatedQty() + ") vượt quá tồn kho gốc (" + product.masterStock() + ").");
            }
            inv = inventoryFacade.adjustAllocation(actorId, campaignId, saved.getId(), product.id(), req.allocatedQty());
        } else {
            inv = inventoryFacade.findByCampaignItemId(saved.getId()).orElseThrow();
        }

        auditLogService.record(actorId, campaignId, "CAMPAIGN_UPDATE_ITEM", "CampaignItem", String.valueOf(saved.getId()),
                oldData, Map.of("salePrice", saved.getSalePrice(), "maxQtyPerUser", saved.getMaxQtyPerUser(), "allocatedQty", inv.allocatedQty()),
                "Cập nhật cấu hình giá/kho cho '" + product.name() + "' (không ảnh hưởng đơn đã chốt giá)");
        cacheService.evictAfterCommit("products:", "campaigns:");
        return toItemView(campaign, saved, product, inv);
    }

    @Transactional
    public CampaignItemView restockProductInActiveCampaign(Long actorId, Long productId, int addAmount) {
        ProductDto updatedMaster = productFacade.adjustMasterStock(actorId, productId, addAmount);
        Optional<CampaignItemView> active = findActiveItemByProductId(productId);
        if (active.isPresent()) {
            CampaignItemView view = active.get();
            InventoryDto inv = inventoryFacade.restock(actorId, view.campaignId(), view.campaignItemId(), productId, addAmount);
            cacheService.evictAfterCommit("products:", "campaigns:");
            return new CampaignItemView(
                    view.id(), view.campaignItemId(), view.campaignId(), view.campaignName(), view.campaignStatus(),
                    view.campaignStartAt(), view.campaignEndAt(), view.skuCode(), view.name(), view.category(), view.brand(),
                    view.supplierCode(), view.supplierName(), view.price(), view.originalPrice(), view.safetyFloorPrice(),
                    view.maxQtyPerUser(), view.imageUrl(), view.description(), view.specs(), view.rating(), view.reviewCount(),
                    view.badge(), view.isFlashSale(), inv.allocatedQty(), inv.remainingQty(), inv.heldQty(), inv.soldQty(),
                    updatedMaster.masterStock(), view.createdAt(), Instant.now()
            );
        }
        return findStorefrontProductDetail(productId);
    }

    /**
     * Background Worker: Auto-open UPCOMING and Auto-close ACTIVE campaigns by server clock (BR-01).
     */
    @Scheduled(fixedDelay = 10000)
    public void syncCampaignLifecycle() {
        lockService.executeWithLock("worker:campaign-lifecycle", Duration.ofSeconds(8), this::runLifecycleSync);
    }

    @Transactional
    public void runLifecycleSync() {
        Instant now = Instant.now();
        for (FlashSaleCampaignEntity c : campaignRepo.findByStatusAndStartAtLessThanEqual("UPCOMING", now)) {
            c.setStatus("ACTIVE");
            c.setUpdatedAt(now);
            campaignRepo.save(c);
            auditLogService.record(null, c.getId(), "CAMPAIGN_AUTO_START", "Campaign", String.valueOf(c.getId()),
                    Map.of("status", "UPCOMING"), Map.of("status", "ACTIVE"), "Tự động mở bán chiến dịch theo giờ máy chủ");
            emitCampaignUpdated(c);
            log.info("Campaign #{} '{}' transitioned UPCOMING -> ACTIVE", c.getId(), c.getCampaignName());
        }
        for (FlashSaleCampaignEntity c : campaignRepo.findByStatusAndEndAtLessThanEqual("ACTIVE", now)) {
            c.setStatus("ENDED");
            c.setUpdatedAt(now);
            campaignRepo.save(c);
            auditLogService.record(null, c.getId(), "CAMPAIGN_AUTO_END", "Campaign", String.valueOf(c.getId()),
                    Map.of("status", "ACTIVE"), Map.of("status", "ENDED"), "Tự động đóng chiến dịch khi hết khung giờ");
            emitCampaignUpdated(c);
            log.info("Campaign #{} '{}' transitioned ACTIVE -> ENDED", c.getId(), c.getCampaignName());
        }
    }

    // ---- Storefront Queries (used by cached Product & Campaign controllers) ----

    public List<CampaignItemView> queryStorefrontProducts(String search, String category, String brand, String flashSale, Long campaignId, String sort) {
        List<CampaignItemView> base = (campaignId != null)
                ? findItemsByCampaignId(campaignId)
                : findAllActiveStorefrontItems();

        var stream = base.stream();
        if (search != null && !search.isBlank()) {
            String kw = search.trim().toLowerCase();
            stream = stream.filter(p ->
                    p.name().toLowerCase().contains(kw)
                            || p.brand().toLowerCase().contains(kw)
                            || p.category().toLowerCase().contains(kw)
                            || (p.description() != null && p.description().toLowerCase().contains(kw))
                            || p.skuCode().toLowerCase().contains(kw)
            );
        }
        if (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) {
            stream = stream.filter(p -> p.category().equalsIgnoreCase(category));
        }
        if (brand != null && !brand.isBlank() && !"ALL".equalsIgnoreCase(brand)) {
            stream = stream.filter(p -> p.brand().equalsIgnoreCase(brand));
        }
        if ("true".equalsIgnoreCase(flashSale)) {
            stream = stream.filter(CampaignItemView::isFlashSale);
        }

        Comparator<CampaignItemView> comparator = switch (sort != null ? sort : "popular") {
            case "price_asc" -> Comparator.comparing(CampaignItemView::price).thenComparing(CampaignItemView::id);
            case "price_desc" -> Comparator.comparing(CampaignItemView::price).reversed().thenComparing(CampaignItemView::id);
            case "discount" -> Comparator.comparingDouble((CampaignItemView p) -> {
                if (p.originalPrice() == null || p.originalPrice().signum() <= 0) return 0.0;
                return p.originalPrice().subtract(p.price()).doubleValue() / p.originalPrice().doubleValue();
            }).reversed().thenComparing(CampaignItemView::id);
            case "bestseller" -> Comparator.comparingInt(CampaignItemView::soldStock).reversed().thenComparing(CampaignItemView::id);
            case "stock_asc" -> Comparator.comparingInt(CampaignItemView::availableStock).thenComparing(CampaignItemView::id);
            default -> Comparator.comparing(CampaignItemView::id);
        };

        return stream.sorted(comparator).toList();
    }

    public CampaignItemView findStorefrontProductDetail(Long productId) {
        Optional<CampaignItemView> active = findActiveItemByProductId(productId);
        if (active.isPresent()) return active.get();

        ProductDto p = productFacade.findById(productId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy sản phẩm #" + productId));
        // Fallback if product is not in active campaign
        return new CampaignItemView(
                p.id(), null, null, null, "NONE", null, null,
                p.skuCode(), p.name(), p.category(), p.brand(), p.supplierCode(), p.supplierName(),
                p.originalPrice(), p.originalPrice(), p.safetyFloorPrice(), 5,
                p.imageUrl(), p.description(), p.specs(), p.rating(), p.reviewCount(),
                p.badge(), false, p.masterStock(), p.masterStock(), 0, 0, p.masterStock(),
                p.createdAt(), p.updatedAt()
        );
    }

    public List<Map<String, Object>> getStorefrontCategories() {
        List<CampaignItemView> all = findAllActiveStorefrontItems();
        Map<String, List<CampaignItemView>> byCat = all.stream()
                .collect(Collectors.groupingBy(CampaignItemView::category));
        return byCat.entrySet().stream()
                .map(e -> {
                    BigDecimal minPrice = e.getValue().stream()
                            .map(CampaignItemView::price)
                            .min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("category", e.getKey());
                    m.put("count", e.getValue().size());
                    m.put("minPrice", minPrice);
                    return m;
                })
                .sorted((a, b) -> Integer.compare((Integer) b.get("count"), (Integer) a.get("count")))
                .toList();
    }

    public Map<String, Object> getStorefrontStats() {
        List<CampaignItemView> all = findAllActiveStorefrontItems();
        long flashCount = all.stream().filter(CampaignItemView::isFlashSale).count();
        int available = all.stream().mapToInt(CampaignItemView::availableStock).sum();
        int reserved = all.stream().mapToInt(CampaignItemView::reservedStock).sum();
        int sold = all.stream().mapToInt(CampaignItemView::soldStock).sum();
        return Map.of(
                "totalProducts", all.size(),
                "flashSaleCount", flashCount,
                "totalAvailableStock", available,
                "totalReservedStock", reserved,
                "totalSoldStock", sold
        );
    }

    // ---- CampaignFacade (Public API) ----

    @Override
    public List<CampaignDto> findAllCampaigns() {
        return campaignRepo.findAllByOrderByStartAtDesc().stream().map(this::toCampaignDto).toList();
    }

    @Override
    public Optional<CampaignDto> findCampaignById(Long id) {
        return campaignRepo.findById(id).map(this::toCampaignDto);
    }

    @Override
    public Optional<CampaignItemView> findItemByCampaignItemId(Long campaignItemId) {
        return itemRepo.findById(campaignItemId).map(item -> {
            FlashSaleCampaignEntity c = campaignRepo.findById(item.getCampaignId()).orElseThrow();
            ProductDto p = productFacade.findById(item.getProductId()).orElseThrow();
            InventoryDto inv = inventoryFacade.findByCampaignItemId(item.getId()).orElseThrow();
            return toItemView(c, item, p, inv);
        });
    }

    @Override
    public Optional<CampaignItemView> findActiveItemByProductId(Long productId) {
        List<FlashSaleCampaignEntity> activeCampaigns = campaignRepo.findByStatusOrderByStartAtAsc("ACTIVE");
        for (FlashSaleCampaignEntity c : activeCampaigns) {
            Optional<CampaignItemEntity> itemOpt = itemRepo.findByCampaignIdAndProductId(c.getId(), productId);
            if (itemOpt.isPresent()) {
                ProductDto p = productFacade.findById(productId).orElseThrow();
                InventoryDto inv = inventoryFacade.findByCampaignItemId(itemOpt.get().getId()).orElseThrow();
                return Optional.of(toItemView(c, itemOpt.get(), p, inv));
            }
        }
        return Optional.empty();
    }

    @Override
    public List<CampaignItemView> findAllActiveStorefrontItems() {
        List<ProductDto> products = productFacade.findAll();
        List<FlashSaleCampaignEntity> activeCampaigns = campaignRepo.findByStatusOrderByStartAtAsc("ACTIVE");
        Map<Long, FlashSaleCampaignEntity> campaignMap = activeCampaigns.stream()
                .collect(Collectors.toMap(FlashSaleCampaignEntity::getId, Function.identity()));

        List<CampaignItemEntity> activeItems = activeCampaigns.isEmpty()
                ? List.of()
                : itemRepo.findByCampaignIdInOrderByIdAsc(campaignMap.keySet());

        Map<Long, CampaignItemEntity> itemByProduct = new LinkedHashMap<>();
        for (CampaignItemEntity item : activeItems) {
            itemByProduct.putIfAbsent(item.getProductId(), item);
        }

        List<Long> itemIds = itemByProduct.values().stream().map(CampaignItemEntity::getId).toList();
        Map<Long, InventoryDto> invMap = inventoryFacade.findByCampaignItemIdsAsMap(itemIds);

        List<CampaignItemView> views = new ArrayList<>();
        for (ProductDto p : products) {
            CampaignItemEntity ci = itemByProduct.get(p.id());
            if (ci != null) {
                FlashSaleCampaignEntity c = campaignMap.get(ci.getCampaignId());
                InventoryDto inv = invMap.get(ci.getId());
                if (c != null && inv != null) {
                    views.add(toItemView(c, ci, p, inv));
                    continue;
                }
            }
            views.add(new CampaignItemView(
                    p.id(), null, null, null, "NONE", null, null,
                    p.skuCode(), p.name(), p.category(), p.brand(), p.supplierCode(), p.supplierName(),
                    p.originalPrice(), p.originalPrice(), p.safetyFloorPrice(), 5,
                    p.imageUrl(), p.description(), p.specs(), p.rating(), p.reviewCount(),
                    p.badge(), false, p.masterStock(), p.masterStock(), 0, 0, p.masterStock(),
                    p.createdAt(), p.updatedAt()
            ));
        }
        return views;
    }

    @Override
    public List<CampaignItemView> findItemsByCampaignId(Long campaignId) {
        FlashSaleCampaignEntity c = campaignRepo.findById(campaignId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy chiến dịch #" + campaignId));
        List<CampaignItemEntity> items = itemRepo.findByCampaignIdOrderByIdAsc(campaignId);
        if (items.isEmpty()) return List.of();
        Map<Long, ProductDto> productMap = productFacade.findAllAsMap();
        Map<Long, InventoryDto> invMap = inventoryFacade.findByCampaignItemIdsAsMap(
                items.stream().map(CampaignItemEntity::getId).toList()
        );
        return items.stream()
                .filter(i -> productMap.containsKey(i.getProductId()) && invMap.containsKey(i.getId()))
                .map(i -> toItemView(c, i, productMap.get(i.getProductId()), invMap.get(i.getId())))
                .toList();
    }

    @Override
    @Transactional
    public CampaignDto ensureSeedCampaign(String slug, String name, Instant startAt, Instant endAt, String status, Long createdBy) {
        return campaignRepo.findBySlug(slug)
                .map(existing -> {
                    Instant now = Instant.now();
                    if ("ACTIVE".equals(status) && !"CANCELLED".equals(existing.getStatus())
                            && ("ENDED".equals(existing.getStatus()) || existing.getEndAt().isBefore(now.plusSeconds(3600)))) {
                        existing.setStatus("ACTIVE");
                        existing.setStartAt(startAt);
                        existing.setEndAt(endAt);
                        existing.setUpdatedAt(now);
                        return toCampaignDto(campaignRepo.save(existing));
                    }
                    if ("UPCOMING".equals(status) && !"CANCELLED".equals(existing.getStatus())
                            && existing.getEndAt().isBefore(now)) {
                        existing.setStatus("UPCOMING");
                        existing.setStartAt(startAt);
                        existing.setEndAt(endAt);
                        existing.setUpdatedAt(now);
                        return toCampaignDto(campaignRepo.save(existing));
                    }
                    return toCampaignDto(existing);
                })
                .orElseGet(() -> {
                    FlashSaleCampaignEntity c = new FlashSaleCampaignEntity();
                    c.setSlug(slug);
                    c.setCampaignName(name);
                    c.setStartAt(startAt);
                    c.setEndAt(endAt);
                    c.setStatus(status);
                    c.setCombinable(false);
                    c.setBannerDesktopUrl("/images/hero-banner-1.jpg");
                    c.setBannerMobileUrl("/images/hero-banner-1.jpg");
                    c.setCreatedBy(createdBy);
                    c.setCreatedAt(Instant.now());
                    c.setUpdatedAt(Instant.now());
                    return toCampaignDto(campaignRepo.save(c));
                });
    }

    @Override
    @Transactional
    public CampaignItemView ensureSeedCampaignItem(Long campaignId, Long productId, BigDecimal salePrice, int maxQtyPerUser, int allocatedQty, int initialSoldQty) {
        FlashSaleCampaignEntity c = campaignRepo.findById(campaignId).orElseThrow();
        ProductDto p = productFacade.findById(productId).orElseThrow();
        CampaignItemEntity item = itemRepo.findByCampaignIdAndProductId(campaignId, productId)
                .orElseGet(() -> {
                    CampaignItemEntity e = new CampaignItemEntity();
                    e.setCampaignId(campaignId);
                    e.setProductId(productId);
                    e.setSkuCode(p.skuCode());
                    e.setOriginalPrice(p.originalPrice());
                    e.setFloorPrice(p.safetyFloorPrice());
                    e.setDiscountType("FIXED_PRICE");
                    e.setDiscountValue(p.originalPrice().subtract(salePrice));
                    e.setSalePrice(salePrice);
                    e.setMaxQtyPerUser(maxQtyPerUser);
                    e.setCreatedAt(Instant.now());
                    e.setUpdatedAt(Instant.now());
                    return itemRepo.save(e);
                });
        InventoryDto inv = inventoryFacade.initInventory(item.getId(), allocatedQty, initialSoldQty);
        return toItemView(c, item, p, inv);
    }

    private void validateItemPricingAndStock(ProductDto product, BigDecimal salePrice, int allocatedQty, int maxQtyPerUser) {
        if (salePrice.compareTo(product.originalPrice()) >= 0) {
            throw EfssException.badRequest("BR_02_INVALID_PRICE",
                    "Giá khuyến mãi (" + salePrice + ") phải nhỏ hơn giá gốc (" + product.originalPrice() + ").");
        }
        if (salePrice.compareTo(product.safetyFloorPrice()) < 0) {
            throw EfssException.badRequest("SAFETY_FLOOR_VIOLATION",
                    "Giá khuyến mãi (" + salePrice + ") thấp hơn giá sàn an toàn (" + product.safetyFloorPrice() + ").");
        }
        if (allocatedQty > product.masterStock()) {
            throw EfssException.badRequest("BR_03_EXCEEDS_MASTER",
                    "Số lượng phân bổ (" + allocatedQty + ") vượt quá tồn kho khả dụng (" + product.masterStock() + ").");
        }
        if (maxQtyPerUser < 1) {
            throw EfssException.badRequest("BR_05_INVALID_LIMIT", "Giới hạn mua mỗi tài khoản phải >= 1.");
        }
    }

    private void emitCampaignUpdated(FlashSaleCampaignEntity c) {
        cacheService.evictAfterCommit("campaigns:", "products:");
        outboxService.enqueue("Campaign", String.valueOf(c.getId()), "campaign_updated", Map.of(
                "campaignId", c.getId(),
                "status", c.getStatus(),
                "startAt", c.getStartAt().toString(),
                "endAt", c.getEndAt().toString()
        ));
    }

    private CampaignDto toCampaignDto(FlashSaleCampaignEntity c) {
        int count = (int) itemRepo.countByCampaignId(c.getId());
        return new CampaignDto(
                c.getId(), c.getCampaignName(), c.getSlug(), c.getStartAt(), c.getEndAt(),
                c.getStatus(), c.isCombinable(), c.getBannerDesktopUrl(), c.getBannerMobileUrl(),
                c.getCreatedBy(), c.getCreatedAt(), count
        );
    }

    private CampaignItemView toItemView(FlashSaleCampaignEntity c, CampaignItemEntity item, ProductDto p, InventoryDto inv) {
        boolean isFlash = "ACTIVE".equals(c.getStatus());
        return new CampaignItemView(
                p.id(), item.getId(), c.getId(), c.getCampaignName(), c.getStatus(), c.getStartAt(), c.getEndAt(),
                p.skuCode(), p.name(), p.category(), p.brand(), p.supplierCode(), p.supplierName(),
                item.getSalePrice(), item.getOriginalPrice(), p.safetyFloorPrice(), item.getMaxQtyPerUser(),
                p.imageUrl(), p.description(), p.specs(), p.rating(), p.reviewCount(),
                p.badge() != null ? p.badge() : "FLASH SALE", isFlash,
                inv.allocatedQty(), inv.remainingQty(), inv.heldQty(), inv.soldQty(), p.masterStock(),
                item.getCreatedAt(), item.getUpdatedAt()
        );
    }
}
