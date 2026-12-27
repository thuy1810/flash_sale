package com.efss.product.internal.controller;

import com.efss.product.ProductDto;
import com.efss.product.internal.dto.ProductRequests.*;
import com.efss.product.internal.service.ProductService;
import com.efss.shared.EfssPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping({"/api/admin/master-products"})
public class AdminProductController {
    private final ProductService productService;

    public AdminProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public ProductDto create(@AuthenticationPrincipal EfssPrincipal actor, @Valid @RequestBody CreateProductRequest req) {
        return productService.createProduct(actor, req);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public ProductDto update(
            @AuthenticationPrincipal EfssPrincipal actor,
            @PathVariable Long id,
            @Valid @RequestBody UpdateProductRequest req
    ) {
        return productService.updateProduct(actor, id, req);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> delete(@AuthenticationPrincipal EfssPrincipal actor, @PathVariable Long id) {
        productService.softDeleteProduct(actor, id);
        return Map.of("deleted", true, "id", id);
    }
}
