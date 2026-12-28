package com.project.app.repository;

import com.project.app.entity.OrderDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface OrderDetailRepository extends JpaRepository<OrderDetail, Long> {

    List<OrderDetail> findAllByOrderOrderIdOrderByLineNoAsc(Long orderId);

    @Query("""
            SELECT od FROM OrderDetail od
            JOIN FETCH od.order o
            JOIN FETCH od.product p
            JOIN FETCH p.category c
            WHERE o.status = 'PAID'
              AND o.paidAt >= :fromStart
              AND o.paidAt < :toNextStart
              AND (:productType IS NULL OR c.productType = :productType)
            """)
    List<OrderDetail> findPaidDetailsInRange(@Param("fromStart") LocalDateTime fromStart,
                                             @Param("toNextStart") LocalDateTime toNextStart,
                                             @Param("productType") String productType);
}
