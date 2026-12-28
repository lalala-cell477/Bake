package com.project.app.repository;

import com.project.app.entity.OrderSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface OrderSequenceRepository extends JpaRepository<OrderSequence, LocalDate> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM OrderSequence s WHERE s.orderDate = :orderDate")
    Optional<OrderSequence> findByOrderDateForUpdate(@Param("orderDate") LocalDate orderDate);

    /** R-13: Tăng số đơn trong ngày, chưa có dòng thì tạo với số 1. Khóa dòng đến hết transaction. */
    @Modifying
    @Query(value = """
            INSERT INTO order_sequences (order_date, last_no) VALUES (:orderDate, 1)
            ON DUPLICATE KEY UPDATE last_no = last_no + 1
            """, nativeQuery = true)
    void incrementLastNo(@Param("orderDate") LocalDate orderDate);
}
