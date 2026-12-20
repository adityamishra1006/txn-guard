package com.wallet.payflow.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionEventConsumer {

    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "transaction-events", groupId = "payflow-group")
    public void consume(String payload) throws Exception{
        TransactionEvent event = objectMapper.readValue(payload, TransactionEvent.class);
        log.info(
                "Notification: {} - txn {} - amount {}",
                event.getMessage(),
                event.getTransactionId(),
                event.getAmount()
        );
    }
}
