package com.finlogix.dao;

import com.finlogix.beans.Product;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for single-shop {@code products}.
 */
public interface ProductDao {

    Product create(Product product);

    Product update(Product product);

    Product adjustStock(UUID productId, int delta);

    Optional<Product> findById(UUID productId);

    Optional<Product> findByIdForUpdate(UUID productId);

    Optional<Product> findBySkuCode(String skuCode);

    List<Product> findAll(boolean activeOnly, String sportCategory);

    List<Product> findShortfalls();

    boolean existsById(UUID productId);
}
