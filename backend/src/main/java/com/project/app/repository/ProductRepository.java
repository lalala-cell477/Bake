package com.project.app.repository;

import com.project.app.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Integer> {

    List<Product> findAllByDeletedAtIsNullOrderBySortOrderAsc();

    List<Product> findAllByProductIdInAndDeletedAtIsNull(Collection<Integer> productIds);

    Optional<Product> findByProductIdAndDeletedAtIsNull(Integer productId);

    /** R-05: Đếm loại bánh có tồn hôm nay <= ngưỡng. Không có dòng tồn hôm nay = 0 nên vẫn được đếm. */
    @Query("""
            SELECT COUNT(p) FROM Product p
            LEFT JOIN DailyStock ds ON ds.id.productId = p.productId AND ds.id.stockDate = :today
            WHERE p.deletedAt IS NULL
              AND p.category.deletedAt IS NULL
              AND p.category.productType = 'BREAD'
              AND COALESCE(ds.quantity, 0) <= :threshold
            """)
    long countLowStockBreads(@Param("today") LocalDate today, @Param("threshold") int threshold);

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
