package com.efss.campaign.internal.controller;

import com.efss.campaign.CampaignDto;
import com.efss.campaign.CampaignItemView;
import com.efss.campaign.internal.dto.CampaignRequests.*;
import com.efss.campaign.internal.service.CampaignService;
import com.efss.shared.CacheService;
import com.efss.shared.EfssPrincipal;
import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
public class CampaignController {
    private final CampaignService campaignService;
    private final CacheService cacheService;

    public CampaignController(CampaignService campaignService, CacheService cacheService) {
        this.campaignService = campaignService;
        this.cacheService = cacheService;
    }

    // ---- Public Storefront Catalog & Campaigns (Redis Cache-Aside with X-Cache header - QAS-01 / NFR-01) ----

    @GetMapping({"/api/campaigns", "/campaigns"})
    public ResponseEntity<List<CampaignDto>> listCampaigns() {
        var res = cacheService.getOrLoad("campaigns:all", new TypeReference<List<CampaignDto>>() {},
                campaignService::findAllCampaigns);
        return ResponseEntity.ok().header("X-Cache", res.hit() ? "HIT" : "MISS").body(res.value());
    }

    @GetMapping({"/api/campaigns/{id}/items", "/campaigns/{id}/items"})
    public ResponseEntity<List<CampaignItemView>> getCampaignItems(@PathVariable Long id) {
        var res = cacheService.getOrLoad("campaigns:items:" + id, new TypeReference<List<CampaignItemView>>() {},
                () -> campaignService.findItemsByCampaignId(id));
        return ResponseEntity.ok().header("X-Cache", res.hit() ? "HIT" : "MISS").body(res.value());
    }

    @GetMapping({"/api/products", "/products"})
    public ResponseEntity<List<CampaignItemView>> listStorefrontProducts(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) String flashSale,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) String sort
    ) {
        String cacheKey = "products:list:" + search + ":" + category + ":" + brand + ":" + flashSale + ":" + campaignId + ":" + sort;
        var res = cacheService.getOrLoad(cacheKey, new TypeReference<List<CampaignItemView>>() {},
                () -> campaignService.queryStorefrontProducts(search, category, brand, flashSale, campaignId, sort));
        return ResponseEntity.ok().header("X-Cache", res.hit() ? "HIT" : "MISS").body(res.value());
    }

    @GetMapping({"/api/products/categories", "/products/categories"})
    public ResponseEntity<List<Map<String, Object>>> getCategories() {
        var res = cacheService.getOrLoad("products:categories", new TypeReference<List<Map<String, Object>>>() {},
                campaignService::getStorefrontCategories);
        return ResponseEntity.ok().header("X-Cache", res.hit() ? "HIT" : "MISS").body(res.value());
    }

    @GetMapping({"/api/products/stats", "/products/stats"})
    public ResponseEntity<Map<String, Object>> getStats() {
        var res = cacheService.getOrLoad("products:stats", new TypeReference<Map<String, Object>>() {},
                campaignService::getStorefrontStats);
        return ResponseEntity.ok().header("X-Cache", res.hit() ? "HIT" : "MISS").body(res.value());
    }

    @GetMapping({"/api/products/{id}", "/products/{id}"})
    public ResponseEntity<CampaignItemView> getProductDetail(@PathVariable Long id) {
        var res = cacheService.getOrLoad("products:detail:" + id, new TypeReference<CampaignItemView>() {},
                () -> campaignService.findStorefrontProductDetail(id));
        return ResponseEntity.ok().header("X-Cache", res.hit() ? "HIT" : "MISS").body(res.value());
    }

    // ---- Internal Management APIs (Strict RBAC per 5 roles) ----

    @GetMapping({"/api/admin/products", "/admin/products"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','SALES_SUPPORT','OPERATIONS')")
    public List<CampaignItemView> adminListProducts() {
        return campaignService.findAllActiveStorefrontItems();
    }

    @PatchMapping({"/api/admin/products/{id}/restock", "/admin/products/{id}/restock"})
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS','MERCHANDISER')")
    public CampaignItemView adminRestockProduct(
            @AuthenticationPrincipal EfssPrincipal actor,
            @PathVariable Long id,
            @Valid @RequestBody RestockRequest req
    ) {
        return campaignService.restockProductInActiveCampaign(actor.userId(), id, req.amount());
    }

    @GetMapping({"/api/admin/campaigns", "/admin/campaigns"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','SALES_SUPPORT','OPERATIONS')")
    public List<CampaignDto> adminListCampaigns() {
        return campaignService.findAllCampaigns();
    }

    @PostMapping({"/api/admin/campaigns", "/admin/campaigns"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public ResponseEntity<CampaignDto> createCampaign(
            @AuthenticationPrincipal EfssPrincipal actor,
            @Valid @RequestBody CreateCampaignRequest req
    ) {
        return ResponseEntity.status(201).body(campaignService.createCampaign(actor.userId(), req));
    }

    @PatchMapping({"/api/admin/campaigns/{id}", "/admin/campaigns/{id}"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public CampaignDto updateCampaign(
            @AuthenticationPrincipal EfssPrincipal actor,
            @PathVariable Long id,
            @Valid @RequestBody UpdateCampaignRequest req
    ) {
        return campaignService.updateCampaign(actor.userId(), id, req);
    }

    @PostMapping({"/api/admin/campaigns/{id}/extend", "/admin/campaigns/{id}/extend"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public CampaignDto extendCampaign(
            @AuthenticationPrincipal EfssPrincipal actor,
            @PathVariable Long id,
            @Valid @RequestBody ExtendCampaignRequest req
    ) {
        return campaignService.extendCampaign(actor.userId(), id, req);
    }

    @PostMapping({"/api/admin/campaigns/{id}/emergency-cancel", "/admin/campaigns/{id}/emergency-cancel"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public CampaignDto emergencyCancel(
            @AuthenticationPrincipal EfssPrincipal actor,
            @PathVariable Long id,
            @RequestBody(required = false) CancelCampaignRequest req
    ) {
        return campaignService.emergencyCancelCampaign(actor.userId(), id, req);
    }

    @PostMapping({"/api/admin/campaigns/{id}/items", "/admin/campaigns/{id}/items"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public ResponseEntity<CampaignItemView> addItem(
            @AuthenticationPrincipal EfssPrincipal actor,
            @PathVariable Long id,
            @Valid @RequestBody AddCampaignItemRequest req
    ) {
        return ResponseEntity.status(201).body(campaignService.addCampaignItem(actor.userId(), id, req));
    }

    @PostMapping({"/api/admin/campaigns/{id}/items/by-category", "/admin/campaigns/{id}/items/by-category"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public Map<String, Object> addItemsByCategory(
            @AuthenticationPrincipal EfssPrincipal actor,
            @PathVariable Long id,
            @Valid @RequestBody AddByCategoryRequest req
    ) {
        return campaignService.addItemsByCategory(actor.userId(), id, req);
    }

    @PostMapping({"/api/admin/campaigns/{id}/items/import-excel", "/admin/campaigns/{id}/items/import-excel"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public Map<String, Object> importExcel(
            @AuthenticationPrincipal EfssPrincipal actor,
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file
    ) {
        return campaignService.importItemsFromExcel(actor.userId(), id, file);
    }

    @PatchMapping({"/api/admin/campaigns/{id}/items/{itemId}", "/admin/campaigns/{id}/items/{itemId}"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','OPERATIONS')")
    public CampaignItemView updateItem(
            @AuthenticationPrincipal EfssPrincipal actor,
            @PathVariable Long id,
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateCampaignItemRequest req
    ) {
        return campaignService.updateCampaignItem(actor.userId(), id, itemId, req);
    }
}
