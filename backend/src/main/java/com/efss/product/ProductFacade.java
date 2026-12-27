package com.efss.product;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ProductFacade {
    Optional<ProductDto> findById(Long id);
    Optional<ProductDto> findBySkuCode(String skuCode);
    List<ProductDto> findAll();
    List<ProductDto> findByCategory(String category);
    Map<Long, ProductDto> findAllAsMap();
    long countProducts();
    ProductDto adjustMasterStock(Long adminUserId, Long productId, int delta);
    ProductDto ensureSeedProduct(
            String skuCode, String name, String category, String brand,
            String supplierCode, String supplierName,
            BigDecimal originalPrice, BigDecimal safetyFloorPrice, int masterStock,
            String imageUrl, String description, Map<String, String> specs,
            BigDecimal rating, int reviewCount, String badge
    );
}
