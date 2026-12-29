package com.project.app.repository;

import com.project.app.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RefundRepository extends JpaRepository<Refund, Long> {

    Optional<Refund> findByOrderOrderId(Long orderId);

    List<Refund> findAllByOrderOrderIdIn(Collection<Long> orderIds);
}
