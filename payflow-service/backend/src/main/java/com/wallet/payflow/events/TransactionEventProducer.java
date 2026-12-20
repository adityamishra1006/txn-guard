
package com.wallet.payflow.events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TransactionEventProducer {

    @Qualifier("payflowKafkaTemplate")
    private final KafkaTemplate<String, String> kafkaTemplate;

    private final ObjectMapper objectMapper;

    private static final String TOPIC = "transaction-events";

    public void publish(TransactionEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);

            kafkaTemplate.send(
                    TOPIC,
                    event.getTransactionId().toString(),
                    payload
            );

        } catch (JsonProcessingException e) {
            throw new IllegalStateException(
                    "Failed to serialize transaction event", e);
        }
    }
}
