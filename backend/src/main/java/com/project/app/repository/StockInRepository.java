package com.project.app.repository;

import com.project.app.entity.StockIn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface StockInRepository extends JpaRepository<StockIn, Long> {

    List<StockIn> findAllByStockDate(LocalDate stockDate);
}
