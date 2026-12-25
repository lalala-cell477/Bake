package com.project.app.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "order_date", nullable = false)
    private LocalDate orderDate;

    @Column(name = "order_no", nullable = false)
    private Integer orderNo;

    @Column(name = "dining_type", nullable = false, length = 10)
    private String diningType;

    @Column(name = "status", nullable = false, length = 10)
    private String status;

    @Column(name = "total_quantity", nullable = false)
    private Integer totalQuantity;

    @Column(name = "total_amount", nullable = false)
    private Integer totalAmount;

    @Column(name = "target_amount_8", nullable = false)
    private Integer targetAmount8;

    @Column(name = "tax_amount_8", nullable = false)
    private Integer taxAmount8;

    @Column(name = "target_amount_10", nullable = false)
    private Integer targetAmount10;

    @Column(name = "tax_amount_10", nullable = false)
    private Integer taxAmount10;

    @Column(name = "payment_method", length = 10)
    private String paymentMethod;

    @Column(name = "received_amount")
    private Integer receivedAmount;

    @Column(name = "change_amount")
    private Integer changeAmount;

    @Column(name = "ordered_at", nullable = false)
    private LocalDateTime orderedAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancel_type", length = 10)
    private String cancelType;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
