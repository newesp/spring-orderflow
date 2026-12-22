package com.orderflow.repository;

import com.orderflow.domain.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    @Query("""
            SELECT COUNT(p) AS totalProducts,
                   COALESCE(SUM(CASE WHEN p.active = true THEN 1L ELSE 0L END), 0L) AS activeProducts
            FROM Product p
            """)
    ProductStats fetchProductStats();

    interface ProductStats {
        long getTotalProducts();
        long getActiveProducts();
    }
}
