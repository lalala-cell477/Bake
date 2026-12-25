package com.project.app.repository;

import com.project.app.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Integer> {

    List<Product> findAllByDeletedAtIsNullOrderBySortOrderAsc();

    List<Product> findAllByProductIdInAndDeletedAtIsNull(Collection<Integer> productIds);

    Optional<Product> findByProductIdAndDeletedAtIsNull(Integer productId);
}
