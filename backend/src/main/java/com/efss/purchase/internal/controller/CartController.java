package com.efss.purchase.internal.controller;

import com.efss.purchase.internal.dto.PurchaseRequests.*;
import com.efss.purchase.internal.service.PurchaseService;
import com.efss.shared.EfssPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/cart")
public class CartController {
    private final PurchaseService purchaseService;

    public CartController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @GetMapping
    public Map<String, Object> getCart(@AuthenticationPrincipal EfssPrincipal user) {
        return purchaseService.getCart(user.userId());
    }

    @PostMapping("/items")
    public Map<String, Object> addItem(
            @AuthenticationPrincipal EfssPrincipal user,
            @Valid @RequestBody AddCartItemRequest req
    ) {
        return purchaseService.addToCart(user.userId(), req);
    }

    @PatchMapping("/items/{itemId}")
    public Map<String, Object> updateItem(
            @AuthenticationPrincipal EfssPrincipal user,
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateCartItemRequest req
    ) {
        return purchaseService.updateCartItem(user.userId(), itemId, req.quantity());
    }

    @DeleteMapping
    public Map<String, Object> clearCart(@AuthenticationPrincipal EfssPrincipal user) {
        return purchaseService.clearCart(user.userId());
    }
}
