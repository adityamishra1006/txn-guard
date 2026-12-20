package com.wallet.payflow.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wallet.payflow.entity.OutboxEvent;
import com.wallet.payflow.enums.OutBoxStatus;
import com.wallet.payflow.repository.OutboxEventRepository;
import com.wallet.payflow.service.OutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OutboxServiceImpl implements OutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Override
    public void saveEvent(String aggregateType, UUID aggregateId, String eventType, Object payload) {
        try{
            OutboxEvent event = new OutboxEvent();

            event.setAggregateType(aggregateType);
            event.setAggregateId(aggregateId);
            event.setEventType(eventType);
            event.setPayload(objectMapper.writeValueAsString(payload));
            event.setStatus(OutBoxStatus.PENDING);
            event.setRetryCount(0);
            event.setCreatedAt(LocalDateTime.now());

            outboxEventRepository.save(event);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to save outbox event", e);
        }
    }
}
