package com.project.app.repository;

import com.project.app.entity.DailyStock;
import com.project.app.entity.DailyStockId;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface DailyStockRepository extends JpaRepository<DailyStock, DailyStockId> {

    List<DailyStock> findAllByIdStockDate(LocalDate stockDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ds FROM DailyStock ds WHERE ds.id.stockDate = :stockDate AND ds.id.productId IN :productIds ORDER BY ds.id.productId ASC")
    List<DailyStock> findAllForUpdateByDateAndProductIds(
            @Param("stockDate") LocalDate stockDate,
            @Param("productIds") Collection<Integer> productIds
    );
}
