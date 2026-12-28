package com.project.app.repository;

import com.project.app.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Integer> {

    List<Product> findAllByDeletedAtIsNullOrderBySortOrderAsc();

    List<Product> findAllByProductIdInAndDeletedAtIsNull(Collection<Integer> productIds);

    Optional<Product> findByProductIdAndDeletedAtIsNull(Integer productId);

    @Query("""
            SELECT p FROM Product p
            JOIN FETCH p.category c
            WHERE p.deletedAt IS NULL
              AND c.deletedAt IS NULL
              AND (:productType IS NULL OR c.productType = :productType)
            ORDER BY c.sortOrder ASC, p.sortOrder ASC, p.productId ASC
            """)
    List<Product> findActiveProductsWithCategory(@Param("productType") String productType);
}
