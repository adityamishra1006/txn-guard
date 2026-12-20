package com.wallet.payflow.service;

import com.wallet.payflow.entity.OutboxEvent;

import java.util.UUID;

public interface OutboxService {
    void saveEvent(String aggregateType, UUID aggregate, String eventType, Object payload);
}
