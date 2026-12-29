package com.project.app.repository;

import com.project.app.entity.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.orderId = :orderId")
    Optional<Order> findByIdForUpdate(@Param("orderId") Long orderId);

    List<Order> findAllByStatusAndOrderDateLessThanEqual(String status, LocalDate date);

    List<Order> findAllByStatusAndOrderDateLessThan(String status, LocalDate date);

    long countByOrderDateAndStatus(LocalDate orderDate, String status);

    @Query("""
            SELECT o FROM Order o
            WHERE o.status = 'PAID'
              AND o.paidAt >= :fromStart
              AND o.paidAt < :toNextStart
            """)
    List<Order> findPaidOrdersInRange(@Param("fromStart") LocalDateTime fromStart,
                                      @Param("toNextStart") LocalDateTime toNextStart);

    @Query("""
            SELECT o FROM Order o
            WHERE o.orderDate = :orderDate
              AND (:status IS NULL OR o.status = :status)
              AND (:diningType IS NULL OR o.diningType = :diningType)
              AND (:paymentMethod IS NULL OR o.paymentMethod = :paymentMethod)
              AND (:orderNo IS NULL OR o.orderNo = :orderNo)
            ORDER BY o.orderedAt DESC, o.orderId DESC
            """)
    Page<Order> searchOrderHistory(@Param("orderDate") LocalDate orderDate,
                                   @Param("status") String status,
                                   @Param("diningType") String diningType,
                                   @Param("paymentMethod") String paymentMethod,
                                   @Param("orderNo") Integer orderNo,
                                   Pageable pageable);
}
