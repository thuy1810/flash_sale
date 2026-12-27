package com.efss.reporting.internal.service;

import com.efss.campaign.CampaignDto;
import com.efss.campaign.CampaignFacade;
import com.efss.campaign.CampaignItemView;
import com.efss.inventory.InventoryDto;
import com.efss.inventory.InventoryFacade;
import com.efss.inventory.InventoryHoldDto;
import com.efss.order.OrderDto;
import com.efss.order.OrderFacade;
import com.efss.order.OrderItemDto;
import com.efss.payment.PaymentFacade;
import com.efss.product.ProductDto;
import com.efss.product.ProductFacade;
import com.efss.purchase.PurchaseFacade;
import com.efss.shared.AuditLogEntity;
import com.efss.shared.AuditLogService;
import com.efss.shared.CacheService;
import com.efss.user.UserDto;
import com.efss.user.UserFacade;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReportingService {
    private final CampaignFacade campaignFacade;
    private final ProductFacade productFacade;
    private final InventoryFacade inventoryFacade;
    private final OrderFacade orderFacade;
    private final PurchaseFacade purchaseFacade;
    private final PaymentFacade paymentFacade;
    private final UserFacade userFacade;
    private final AuditLogService auditLogService;
    private final CacheService cacheService;

    public ReportingService(
            CampaignFacade campaignFacade,
            ProductFacade productFacade,
            InventoryFacade inventoryFacade,
            OrderFacade orderFacade,
            PurchaseFacade purchaseFacade,
            PaymentFacade paymentFacade,
            UserFacade userFacade,
            AuditLogService auditLogService,
            CacheService cacheService
    ) {
        this.campaignFacade = campaignFacade;
        this.productFacade = productFacade;
        this.inventoryFacade = inventoryFacade;
        this.orderFacade = orderFacade;
        this.purchaseFacade = purchaseFacade;
        this.paymentFacade = paymentFacade;
        this.userFacade = userFacade;
        this.auditLogService = auditLogService;
        this.cacheService = cacheService;
    }

    public Map<String, Object> getDashboardSummary() {
        List<OrderDto> orders = orderFacade.findAll(null);
        List<InventoryHoldDto> holds = inventoryFacade.findAllHolds(null);
        List<CampaignItemView> items = campaignFacade.findAllActiveStorefrontItems();
        long totalUsers = userFacade.countUsers();

        List<OrderDto> paidOrders = orders.stream().filter(o -> "PAID".equals(o.status())).toList();
        long pendingCount = orders.stream().filter(o -> "PENDING_PAYMENT".equals(o.status())).count();
        long activeHoldsCount = holds.stream().filter(h -> "ACTIVE".equals(h.status())).count();

        BigDecimal totalRevenue = paidOrders.stream()
                .map(OrderDto::totalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int available = items.stream().mapToInt(CampaignItemView::availableStock).sum();
        int reserved = items.stream().mapToInt(CampaignItemView::reservedStock).sum();
        int sold = items.stream().mapToInt(CampaignItemView::soldStock).sum();
        long lowStock = items.stream().filter(p -> p.availableStock() > 0 && p.availableStock() <= 15).count();
        long outOfStock = items.stream().filter(p -> p.availableStock() <= 0).count();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalRevenue", totalRevenue);
        summary.put("totalOrders", orders.size());
        summary.put("paidOrdersCount", paidOrders.size());
        summary.put("pendingOrdersCount", pendingCount);
        summary.put("activeReservationsCount", activeHoldsCount);
        summary.put("totalReservations", holds.size());
        summary.put("totalProducts", items.size());
        summary.put("lowStockCount", lowStock);
        summary.put("outOfStockCount", outOfStock);
        summary.put("totalAvailableStock", available);
        summary.put("totalReservedStock", reserved);
        summary.put("totalSoldStock", sold);
        summary.put("totalUsers", totalUsers);
        summary.put("cache", cacheService.getStats());
        summary.put("paymentCircuitBreaker", paymentFacade.getCircuitBreakerStatus());
        return summary;
    }

    public List<Map<String, Object>> getAdminOrders(String status) {
        List<OrderDto> orders = orderFacade.findAll(status);
        Map<Long, UserDto> users = userFacade.findAllAsMap();
        return orders.stream().map(o -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", o.id());
            m.put("orderCode", o.orderCode());
            m.put("userId", o.userId());
            UserDto u = users.get(o.userId());
            m.put("user", u != null ? Map.of("id", u.id(), "name", u.fullName(), "email", u.email(), "role", u.role()) : null);
            m.put("reservationId", o.purchaseRequestId());
            m.put("totalAmount", o.totalAmount());
            m.put("discountAmount", o.discountAmount());
            m.put("status", o.status());
            m.put("paymentDeadline", o.paymentExpiresAt());
            m.put("paidAt", o.paidAt());
            m.put("createdAt", o.createdAt());
            m.put("items", o.items());
            return m;
        }).toList();
    }

    public List<Map<String, Object>> getAdminReservations(String status) {
        List<InventoryHoldDto> holds = inventoryFacade.findAllHolds(status);
        Map<Long, UserDto> users = userFacade.findAllAsMap();
        Map<Long, CampaignItemView> itemMap = new HashMap<>();
        for (CampaignDto c : campaignFacade.findAllCampaigns()) {
            for (CampaignItemView item : campaignFacade.findItemsByCampaignId(c.id())) {
                itemMap.put(item.campaignItemId(), item);
            }
        }

        // Group holds by purchaseRequestId so multi-item holds appear cleanly like reservations
        Map<Long, List<InventoryHoldDto>> byPr = holds.stream()
                .collect(Collectors.groupingBy(InventoryHoldDto::purchaseRequestId, LinkedHashMap::new, Collectors.toList()));

        List<Map<String, Object>> res = new ArrayList<>();
        for (Map.Entry<Long, List<InventoryHoldDto>> entry : byPr.entrySet()) {
            InventoryHoldDto first = entry.getValue().get(0);
            UserDto u = users.get(first.userId());
            List<Map<String, Object>> items = entry.getValue().stream().map(h -> {
                CampaignItemView view = itemMap.get(h.campaignItemId());
                Map<String, Object> im = new LinkedHashMap<>();
                im.put("id", h.id());
                im.put("productId", view != null ? view.id() : h.campaignItemId());
                im.put("campaignItemId", h.campaignItemId());
                im.put("quantity", h.quantity());
                if (view != null) {
                    im.put("product", Map.of("id", view.id(), "name", view.name(), "skuCode", view.skuCode(), "price", view.price()));
                }
                return im;
            }).toList();

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", first.purchaseRequestId());
            row.put("orderId", first.orderId());
            row.put("userId", first.userId());
            row.put("user", u != null ? Map.of("id", u.id(), "name", u.fullName(), "email", u.email()) : null);
            row.put("status", "CONFIRMED".equals(first.status()) ? "COMPLETED" : ("RELEASED".equals(first.status()) ? "CANCELLED" : first.status()));
            row.put("expiresAt", first.expiresAt());
            row.put("releasedAt", first.releasedAt());
            row.put("createdAt", first.createdAt());
            row.put("items", items);
            res.add(row);
        }
        return res;
    }

    public List<Map<String, Object>> getAuditLogs(int limit, String action) {
        List<AuditLogEntity> logs = auditLogService.getRecent(limit, action);
        Map<Long, UserDto> users = userFacade.findAllAsMap();
        return logs.stream().map(l -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.getId());
            m.put("campaignId", l.getCampaignId());
            m.put("action", l.getAction());
            m.put("resourceType", l.getResourceType());
            m.put("resourceId", l.getResourceId());
            m.put("userId", l.getUserId());
            UserDto u = l.getUserId() != null ? users.get(l.getUserId()) : null;
            m.put("user", u != null ? Map.of("id", u.id(), "name", u.fullName(), "email", u.email(), "role", u.role()) : null);
            m.put("oldData", l.getOldData());
            m.put("newData", l.getNewData());
            m.put("note", l.getNote());
            m.put("createdAt", l.getCreatedAt());
            return m;
        }).toList();
    }

    /**
     * FR-07: Comprehensive Campaign & Supplier Report.
     */
    public Map<String, Object> getReportSummary(Long campaignId, String supplierCode) {
        List<CampaignItemView> items = (campaignId != null)
                ? campaignFacade.findItemsByCampaignId(campaignId)
                : campaignFacade.findAllActiveStorefrontItems();

        if (supplierCode != null && !supplierCode.isBlank() && !"ALL".equalsIgnoreCase(supplierCode)) {
            items = items.stream()
                    .filter(i -> supplierCode.equalsIgnoreCase(i.supplierCode()))
                    .toList();
        }

        List<OrderDto> allOrders = orderFacade.findAll(null);
        Map<String, Long> ordersByStatus = allOrders.stream()
                .collect(Collectors.groupingBy(OrderDto::status, Collectors.counting()));

        BigDecimal paidRevenue = allOrders.stream()
                .filter(o -> "PAID".equals(o.status()))
                .map(OrderDto::totalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalDiscountGiven = allOrders.stream()
                .filter(o -> "PAID".equals(o.status()))
                .map(OrderDto::discountAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Supplier list for filter dropdown
        List<Map<String, String>> suppliers = productFacade.findAll().stream()
                .collect(Collectors.toMap(ProductDto::supplierCode, ProductDto::supplierName, (a, b) -> a))
                .entrySet().stream()
                .map(e -> Map.of("supplierCode", e.getKey(), "supplierName", e.getValue()))
                .sorted(Comparator.comparing(m -> m.get("supplierCode")))
                .toList();

        List<Map<String, Object>> productRows = items.stream()
                .sorted(Comparator.comparingInt(CampaignItemView::soldStock).reversed())
                .map(i -> {
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("productId", i.id());
                    r.put("campaignItemId", i.campaignItemId());
                    r.put("skuCode", i.skuCode());
                    r.put("name", i.name());
                    r.put("category", i.category());
                    r.put("supplierCode", i.supplierCode());
                    r.put("supplierName", i.supplierName());
                    r.put("originalPrice", i.originalPrice());
                    r.put("salePrice", i.price());
                    r.put("allocatedQty", i.totalStock());
                    r.put("remainingQty", i.availableStock());
                    r.put("heldQty", i.reservedStock());
                    r.put("soldQty", i.soldStock());
                    r.put("estimatedRevenue", i.price().multiply(BigDecimal.valueOf(i.soldStock())));
                    return r;
                }).toList();

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("generatedAt", Instant.now().toString());
        report.put("totalPurchaseRequests", purchaseFacade.countAllRequests());
        report.put("succeededRequests", purchaseFacade.countByStatus("SUCCEEDED"));
        report.put("rejectedRequests", purchaseFacade.countByStatus("REJECTED"));
        report.put("ordersByStatus", ordersByStatus);
        report.put("paidRevenue", paidRevenue);
        report.put("totalDiscountGiven", totalDiscountGiven);
        report.put("suppliers", suppliers);
        report.put("products", productRows);
        return report;
    }

    /**
     * NFR-21 & BR-03: Stock Invariant Reconciliation Check (diff must be 0!).
     */
    public Map<String, Object> reconcileInventories() {
        List<InventoryDto> allInvs = inventoryFacade.findAllInventories();
        List<Map<String, Object>> details = new ArrayList<>();
        int discrepancyCount = 0;

        for (InventoryDto inv : allInvs) {
            int sum = inv.remainingQty() + inv.heldQty() + inv.soldQty();
            int diff = sum - inv.allocatedQty();
            boolean negative = inv.remainingQty() < 0 || inv.heldQty() < 0 || inv.soldQty() < 0 || inv.allocatedQty() < 0;
            boolean ok = diff == 0 && !negative;
            if (!ok) discrepancyCount++;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("inventoryId", inv.id());
            row.put("campaignItemId", inv.campaignItemId());
            row.put("allocatedQty", inv.allocatedQty());
            row.put("remainingQty", inv.remainingQty());
            row.put("heldQty", inv.heldQty());
            row.put("soldQty", inv.soldQty());
            row.put("invariantDiff", diff);
            row.put("valid", ok);
            details.add(row);
        }

        // Cross-check active holds vs heldQty
        List<InventoryHoldDto> activeHolds = inventoryFacade.findAllHolds("ACTIVE");
        Map<Long, Integer> activeHoldSumByItem = activeHolds.stream()
                .collect(Collectors.groupingBy(InventoryHoldDto::campaignItemId, Collectors.summingInt(InventoryHoldDto::quantity)));
        int holdMismatches = 0;
        for (InventoryDto inv : allInvs) {
            int activeSum = activeHoldSumByItem.getOrDefault(inv.campaignItemId(), 0);
            if (activeSum != inv.heldQty()) {
                holdMismatches++;
            }
        }

        return Map.of(
                "checkedAt", Instant.now().toString(),
                "healthy", discrepancyCount == 0 && holdMismatches == 0,
                "totalInventoriesChecked", allInvs.size(),
                "invariantDiscrepancies", discrepancyCount,
                "activeHoldMismatches", holdMismatches,
                "items", details
        );
    }

    /**
     * FR-07 & Table 3.5: Export Excel (.xlsx) or CSV report filtered by campaign & supplier.
     */
    @SuppressWarnings("unchecked")
    public byte[] exportReportExcel(Long campaignId, String supplierCode) {
        Map<String, Object> summary = getReportSummary(campaignId, supplierCode);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) summary.get("products");

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("BaoCaoFlashSale");

            CellStyle headerStyle = wb.createCellStyle();
            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.ROSE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            String[] cols = {
                    "STT", "Mã SKU", "Tên sản phẩm", "Ngành hàng", "Mã NCC", "Nhà cung cấp",
                    "Giá gốc (VND)", "Giá Flash Sale (VND)", "Phân bổ", "Còn lại", "Đang giữ", "Đã bán", "Doanh thu ước tính (VND)"
            };
            Row header = sheet.createRow(0);
            for (int i = 0; i < cols.length; i++) {
                Cell c = header.createCell(i);
                c.setCellValue(cols[i]);
                c.setCellStyle(headerStyle);
            }

            int rIdx = 1;
            for (Map<String, Object> r : rows) {
                Row row = sheet.createRow(rIdx);
                row.createCell(0).setCellValue(rIdx);
                row.createCell(1).setCellValue(String.valueOf(r.get("skuCode")));
                row.createCell(2).setCellValue(String.valueOf(r.get("name")));
                row.createCell(3).setCellValue(String.valueOf(r.get("category")));
                row.createCell(4).setCellValue(String.valueOf(r.get("supplierCode")));
                row.createCell(5).setCellValue(String.valueOf(r.get("supplierName")));
                row.createCell(6).setCellValue(((BigDecimal) r.get("originalPrice")).doubleValue());
                row.createCell(7).setCellValue(((BigDecimal) r.get("salePrice")).doubleValue());
                row.createCell(8).setCellValue(((Integer) r.get("allocatedQty")));
                row.createCell(9).setCellValue(((Integer) r.get("remainingQty")));
                row.createCell(10).setCellValue(((Integer) r.get("heldQty")));
                row.createCell(11).setCellValue(((Integer) r.get("soldQty")));
                row.createCell(12).setCellValue(((BigDecimal) r.get("estimatedRevenue")).doubleValue());
                rIdx++;
            }

            for (int i = 0; i < cols.length; i++) {
                sheet.autoSizeColumn(i);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể xuất tệp Excel: " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    public byte[] exportReportCsv(Long campaignId, String supplierCode) {
        Map<String, Object> summary = getReportSummary(campaignId, supplierCode);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) summary.get("products");

        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("STT,SKU,TenSanPham,NganhHang,MaNCC,NhaCungCap,GiaGoc,GiaFlashSale,PhanBo,ConLai,DangGiu,DaBan,DoanhThu\n");
        int idx = 1;
        for (Map<String, Object> r : rows) {
            sb.append(idx++).append(',')
                    .append(escapeCsv(r.get("skuCode"))).append(',')
                    .append(escapeCsv(r.get("name"))).append(',')
                    .append(escapeCsv(r.get("category"))).append(',')
                    .append(escapeCsv(r.get("supplierCode"))).append(',')
                    .append(escapeCsv(r.get("supplierName"))).append(',')
                    .append(r.get("originalPrice")).append(',')
                    .append(r.get("salePrice")).append(',')
                    .append(r.get("allocatedQty")).append(',')
                    .append(r.get("remainingQty")).append(',')
                    .append(r.get("heldQty")).append(',')
                    .append(r.get("soldQty")).append(',')
                    .append(r.get("estimatedRevenue")).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String escapeCsv(Object v) {
        String s = v == null ? "" : String.valueOf(v);
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
