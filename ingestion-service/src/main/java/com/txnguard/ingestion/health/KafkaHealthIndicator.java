package com.txnguard.ingestion.health;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.common.Node;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
public class KafkaHealthIndicator implements HealthIndicator {

    private static final int REQUEST_TIMEOUT_MS = 3000;
    private static final int API_TIMEOUT_MS = 4000;

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServer;

    @Override
    public Health health() {
        Map<String, Object> config = Map.of(
                AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG,bootstrapServer,
                AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, REQUEST_TIMEOUT_MS,
                AdminClientConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, API_TIMEOUT_MS
        );

        try(AdminClient adminClient = AdminClient.create(config)){
            Collection<Node> brokers = adminClient
                    .describeCluster()
                    .nodes()
                    .get(API_TIMEOUT_MS, TimeUnit.MILLISECONDS);

            if(brokers.isEmpty()){
                return Health.down()
                        .withDetail("error", "No kafka broker available")
                        .build();
            }

            return Health.up()
                    .withDetail("brokerCount", brokers.size())
                    .build();

        }catch (InterruptedException ex){
            Thread.currentThread().interrupt();
            return Health.down()
                    .withDetail("error", "Kafka health check interrupted")
                    .build();

        }catch (Exception ex){
            return Health.down()
                    .withDetail("error", ex.getClass().getSimpleName())
                    .build();
        }
    }
}
