package com.wallet.payflow.config;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class TxnGuardKafkaConfig {

    private ProducerFactory<String, String> createProducerFactory(
            String bootstrapServers) {

        Map<String, Object> config = new HashMap<>();

        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.ACKS_CONFIG, "all");
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);

        return new DefaultKafkaProducerFactory<>(config);
    }

    @Bean(name = "payflowKafkaTemplate")
    @Primary
    public KafkaTemplate<String, String> payflowKafkaTemplate(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers) {

        return new KafkaTemplate<>(createProducerFactory(bootstrapServers));
    }

    @Bean(name = "txnGuardKafkaTemplate")
    public KafkaTemplate<String, String> txnGuardKafkaTemplate(
            @Value("${app.txnguard.kafka.bootstrap-servers}") String bootstrapServers) {

        return new KafkaTemplate<>(createProducerFactory(bootstrapServers));
    }
}