package com.txnguard.ingestion.service;

import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Testcontainers(disabledWithoutDocker = true)
class TransactionDeduplicationServiceResilienceTest {

    private static final int REDIS_PORT = 6379;

    @Container
    private static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
                    .withExposedPorts(REDIS_PORT);

    @Test
    void shouldHandleRedisFailureAndRecoverWithNewConnection() {

        LettuceConnectionFactory initialFactory =
                createConnectionFactory(redis);

        GenericContainer<?> recoveredRedis =
                new GenericContainer<>(
                        DockerImageName.parse("redis:7-alpine")
                ).withExposedPorts(REDIS_PORT);

        LettuceConnectionFactory recoveredFactory = null;

        try {
            StringRedisTemplate initialTemplate =
                    createRedisTemplate(initialFactory);

            TransactionDeduplicationService initialService =
                    new TransactionDeduplicationService(initialTemplate);

            // 1. Verify Redis is initially available.
            assertEquals(
                    ReservationStatus.RESERVED,
                    initialService.reserve(UUID.randomUUID().toString()).status()
            );

            // 2. Simulate Redis becoming unavailable.
            redis.stop();

            // 3. Verify service reports Redis connection failure.
            assertThrows(
                    QueryTimeoutException.class,
                    () -> initialService.reserve(
                            UUID.randomUUID().toString()
                    )
            );

            // 4. Start a fresh Redis container.
            recoveredRedis.start();

            // 5. Establish a new Lettuce connection.
            recoveredFactory = createConnectionFactory(recoveredRedis);

            StringRedisTemplate recoveredTemplate =
                    createRedisTemplate(recoveredFactory);

            TransactionDeduplicationService recoveredService =
                    new TransactionDeduplicationService(recoveredTemplate);

            // 6. Verify Redis operations work again with the new connection.
            assertEquals(
                    ReservationStatus.RESERVED,
                    recoveredService.reserve(UUID.randomUUID().toString()).status()
            );

        } finally {
            if (recoveredFactory != null) {
                recoveredFactory.destroy();
            }

            if (recoveredRedis.isRunning()) {
                recoveredRedis.stop();
            }

            initialFactory.destroy();
        }
    }

    private LettuceConnectionFactory createConnectionFactory(
            GenericContainer<?> container
    ) {
        RedisStandaloneConfiguration redisConfig =
                new RedisStandaloneConfiguration(
                        container.getHost(),
                        container.getMappedPort(REDIS_PORT)
                );

        LettuceClientConfiguration clientConfig =
                LettuceClientConfiguration.builder()
                        .commandTimeout(Duration.ofSeconds(3))
                        .build();

        LettuceConnectionFactory factory =
                new LettuceConnectionFactory(
                        redisConfig,
                        clientConfig
                );

        factory.afterPropertiesSet();
        factory.start();

        return factory;
    }

    private StringRedisTemplate createRedisTemplate(
            LettuceConnectionFactory factory
    ) {
        StringRedisTemplate template =
                new StringRedisTemplate(factory);

        template.afterPropertiesSet();

        return template;
    }
}
