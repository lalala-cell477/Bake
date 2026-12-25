package com.project.app.repository;

import com.project.app.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Integer> {

    List<Category> findAllByDeletedAtIsNullOrderBySortOrderAsc();

    Optional<Category> findByCategoryIdAndDeletedAtIsNull(Integer categoryId);
}
