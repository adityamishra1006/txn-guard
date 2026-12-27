package com.txnguard.ingestion.service;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(
        named = "redis.integration",
        matches = "true"
)
class TransactionDeduplicationServiceIntegrationTest {

    private static final String REDIS_HOST = "localhost";
    private static final int REDIS_PORT = 6380;
    private static final String KEY_PREFIX = "txnguard:ingestion:txn:";

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redisTemplate;

    private TransactionDeduplicationService service;
    private String txnId;

    @BeforeAll
    static void setUpRedis() {
        connectionFactory = new LettuceConnectionFactory(
                REDIS_HOST,
                REDIS_PORT
        );

        connectionFactory.afterPropertiesSet();
        connectionFactory.start();

        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();
    }

    @BeforeEach
    void setUp() {
        service = new TransactionDeduplicationService(redisTemplate);
        txnId = UUID.randomUUID().toString();
    }

    @AfterEach
    void cleanUpTestKey() {
        redisTemplate.delete(KEY_PREFIX + txnId);
    }

    @AfterAll
    static void shutDownRedisConnection() {
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    @Test
    void shouldReserveTransactionForFirstAttempt() {
        ReservationResult result = service.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, result.status());
        assertNotNull(result.token());
    }

    @Test
    void shouldSetFiveMinuteTtlForActiveReservation() {
        service.reserve(txnId);

        Long ttl = redisTemplate.getExpire(
                KEY_PREFIX + txnId,
                TimeUnit.SECONDS
        );

        assertNotNull(ttl);
        assertTrue(
                ttl > 0 && ttl <= 300,
                "Active reservation should have a TTL of approximately 5 minutes"
        );
    }

    @Test
    void shouldSetTwentyFourHourTtlAfterCompletion() {
        ReservationResult reservation = service.reserve(txnId);

        boolean completed = service.markCompleted(
                txnId,
                reservation.token()
        );

        assertTrue(completed);

        Long ttl = redisTemplate.getExpire(
                KEY_PREFIX + txnId,
                TimeUnit.SECONDS
        );

        assertNotNull(ttl);
        assertTrue(
                ttl > 0 && ttl <= 86400,
                "Completed transaction should have a TTL of approximately 24 hours"
        );
    }

    @Test
    void shouldReturnInProgressForExistingReservation() {
        ReservationResult first = service.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, first.status());

        ReservationResult second = service.reserve(txnId);

        assertEquals(ReservationStatus.IN_PROGRESS, second.status());
        assertNull(second.token());
    }

    @Test
    void shouldReturnCompletedAfterSuccessfulCompletion() {
        ReservationResult reservation = service.reserve(txnId);

        boolean completed = service.markCompleted(
                txnId,
                reservation.token()
        );

        assertTrue(completed);

        ReservationResult nextAttempt = service.reserve(txnId);

        assertEquals(ReservationStatus.COMPLETED, nextAttempt.status());
        assertNull(nextAttempt.token());
    }

    @Test
    void shouldRejectCompletionWithIncorrectToken() {
        service.reserve(txnId);

        boolean completed = service.markCompleted(
                txnId,
                "incorrect-token"
        );

        assertFalse(completed);

        ReservationResult nextAttempt = service.reserve(txnId);

        assertEquals(ReservationStatus.IN_PROGRESS, nextAttempt.status());
    }

    @Test
    void shouldRejectReleaseWithIncorrectToken() {
        service.reserve(txnId);

        boolean released = service.releaseReservation(
                txnId,
                "incorrect-token"
        );

        assertFalse(released);

        ReservationResult nextAttempt = service.reserve(txnId);

        assertEquals(ReservationStatus.IN_PROGRESS, nextAttempt.status());
    }

    @Test
    void shouldAllowCorrectTokenToReleaseReservation() {
        ReservationResult reservation = service.reserve(txnId);

        boolean released = service.releaseReservation(
                txnId,
                reservation.token()
        );

        assertTrue(released);

        ReservationResult nextAttempt = service.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, nextAttempt.status());
        assertNotNull(nextAttempt.token());
    }
}
