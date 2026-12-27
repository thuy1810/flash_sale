package com.efss.reporting.internal.controller;

import com.efss.reporting.internal.service.ReportingService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class ReportingController {
    private final ReportingService reportingService;

    public ReportingController(ReportingService reportingService) {
        this.reportingService = reportingService;
    }

    @GetMapping({"/api/admin/dashboard", "/admin/dashboard"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','SALES_SUPPORT','OPERATIONS')")
    public Map<String, Object> dashboard() {
        return reportingService.getDashboardSummary();
    }

    @GetMapping({"/api/admin/orders", "/admin/orders"})
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS','MERCHANDISER','SALES_SUPPORT')")
    public List<Map<String, Object>> orders(@RequestParam(required = false) String status) {
        return reportingService.getAdminOrders(status);
    }

    @GetMapping({"/api/admin/reservations", "/admin/reservations"})
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS')")
    public List<Map<String, Object>> reservations(@RequestParam(required = false) String status) {
        return reportingService.getAdminReservations(status);
    }

    @GetMapping({"/api/admin/audit-logs", "/admin/audit-logs"})
    @PreAuthorize("hasRole('ADMIN')")
    public List<Map<String, Object>> auditLogs(
            @RequestParam(defaultValue = "100") int limit,
            @RequestParam(required = false) String action
    ) {
        return reportingService.getAuditLogs(limit, action);
    }

    @GetMapping("/api/reporting/summary")
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','SALES_SUPPORT','OPERATIONS')")
    public Map<String, Object> reportSummary(
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) String supplierCode
    ) {
        return reportingService.getReportSummary(campaignId, supplierCode);
    }

    @GetMapping("/api/reporting/reconcile")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS')")
    public Map<String, Object> reconcile() {
        return reportingService.reconcileInventories();
    }

    @GetMapping("/api/reporting/export")
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','OPERATIONS')")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam(defaultValue = "xlsx") String format,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) String supplierCode
    ) {
        if ("csv".equalsIgnoreCase(format)) {
            byte[] csv = reportingService.exportReportCsv(campaignId, supplierCode);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=efss-flash-sale-report.csv")
                    .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                    .body(csv);
        }
        byte[] xlsx = reportingService.exportReportExcel(campaignId, supplierCode);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=efss-flash-sale-report.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(xlsx);
    }
}
