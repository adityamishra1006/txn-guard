package com.txnguard.ingestion.service;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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


    @Test
    void shouldAllowOnlyOneReservationDuringConcurrentAttempts()
            throws Exception {

        int threadCount = 10;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<ReservationResult>> futures = new ArrayList<>();

            for (int i = 0; i < threadCount; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();

                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Start signal timed out");
                    }

                    return service.reserve(txnId);
                }));
            }

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            long reservedCount = 0;

            for (Future<ReservationResult> future : futures) {
                if (future.get(10, TimeUnit.SECONDS).status()
                        == ReservationStatus.RESERVED) {
                    reservedCount++;
                }
            }

            assertEquals(1, reservedCount);
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void shouldAllowNewReservationAfterReservationExpires() {

        ReservationResult first = service.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, first.status());

        String key = KEY_PREFIX + txnId;

        // Shorten the actual Redis key TTL to one second.
        assertTrue(redisTemplate.expire(key, Duration.ofSeconds(1)));

        try {
            Thread.sleep(1500);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Test interrupted", ex);
        }

        ReservationResult second = service.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, second.status());
        assertNotNull(second.token());
        assertNotEquals(first.token(), second.token());
    }

    @Test
    void shouldRejectCompletionWithStaleReservationToken() {

        ReservationResult first = service.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, first.status());

        assertTrue(redisTemplate.expire(
                KEY_PREFIX + txnId,
                Duration.ofSeconds(1)
        ));

        try {
            Thread.sleep(1500);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Test interrupted", ex);
        }

        ReservationResult second = service.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, second.status());

        boolean completed = service.markCompleted(
                txnId,
                first.token()
        );

        assertFalse(completed);

        assertEquals(
                ReservationStatus.IN_PROGRESS,
                service.reserve(txnId).status()
        );
    }

    @Test
    void shouldRejectReleaseWithStaleReservationToken() {

        ReservationResult first = service.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, first.status());

        assertTrue(redisTemplate.expire(
                KEY_PREFIX + txnId,
                Duration.ofSeconds(1)
        ));

        try {
            Thread.sleep(1500);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Test interrupted", ex);
        }

        ReservationResult second = service.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, second.status());

        boolean released = service.releaseReservation(
                txnId,
                first.token()
        );

        assertFalse(released);

        assertEquals(
                ReservationStatus.IN_PROGRESS,
                service.reserve(txnId).status()
        );
    }

    @Test
    void shouldApplyCustomReservationTtl() {

        Duration customReservationTtl = Duration.ofSeconds(120);

        TransactionDeduplicationService customService =
                new TransactionDeduplicationService(
                        redisTemplate,
                        customReservationTtl,
                        Duration.ofHours(24)
                );

        ReservationResult result = customService.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, result.status());

        Long ttl = redisTemplate.getExpire(
                KEY_PREFIX + txnId,
                TimeUnit.SECONDS
        );

        assertNotNull(ttl);
        assertTrue(
                ttl > 0 && ttl <= 120,
                "Reservation should use the configured 120-second TTL"
        );
    }

    @Test
    void shouldApplyCustomCompletedTransactionTtl() {

        Duration customCompletedTtl = Duration.ofSeconds(180);

        TransactionDeduplicationService customService =
                new TransactionDeduplicationService(
                        redisTemplate,
                        Duration.ofMinutes(5),
                        customCompletedTtl
                );

        ReservationResult reservation = customService.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, reservation.status());

        boolean completed = customService.markCompleted(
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
                ttl > 0 && ttl <= 180,
                "Completed transaction should use the configured 180-second TTL"
        );
    }

    @Test
    void shouldAllowNewReservationAfterCompletedKeyExpires() {

        TransactionDeduplicationService customService =
                new TransactionDeduplicationService(
                        redisTemplate,
                        Duration.ofMinutes(5),
                        Duration.ofSeconds(2)
                );

        ReservationResult first = customService.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, first.status());

        boolean completed = customService.markCompleted(
                txnId,
                first.token()
        );

        assertTrue(completed);

        assertEquals(
                ReservationStatus.COMPLETED,
                customService.reserve(txnId).status()
        );

        try {
            Thread.sleep(2500);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Test interrupted", ex);
        }

        ReservationResult second = customService.reserve(txnId);

        assertEquals(ReservationStatus.RESERVED, second.status());
        assertNotNull(second.token());
        assertNotEquals(first.token(), second.token());
    }
}
