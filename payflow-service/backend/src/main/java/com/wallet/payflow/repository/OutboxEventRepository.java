package com.wallet.payflow.repository;

import com.wallet.payflow.entity.OutboxEvent;
import com.wallet.payflow.enums.OutBoxStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    List<OutboxEvent> findByStatusOrderByCreatedAtAsc(OutBoxStatus status);
    List<OutboxEvent> findTop50ByStatusOrderByCreatedAtAsc(OutBoxStatus status);
}
