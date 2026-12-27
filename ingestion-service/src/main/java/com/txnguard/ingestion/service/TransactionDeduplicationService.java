
package com.txnguard.ingestion.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransactionDeduplicationService {

    private static final String KEY_PREFIX = "txnguard:ingestion:txn:";

    private static final Duration RESERVATION_TTL = Duration.ofMinutes(5);
    private static final Duration COMPLETED_TTL = Duration.ofHours(24);

    private static final String RESERVE_SCRIPT_SOURCE =
            "local value = redis.call('get', KEYS[1]); " +
                    "if not value then " +
                    "redis.call('set', KEYS[1], ARGV[1], 'EX', ARGV[2]); " +
                    "return 1; " +
                    "elseif value == 'COMPLETED' then " +
                    "return 3; " +
                    "else return 2; end";

    private static final String COMPLETE_SCRIPT_SOURCE =
            "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                    "redis.call('set', KEYS[1], 'COMPLETED', 'EX', ARGV[2]); " +
                    "return 1; " +
                    "else return 0; end";

    private static final String RELEASE_SCRIPT_SOURCE =
            "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                    "return redis.call('del', KEYS[1]); " +
                    "else return 0; end";

    private static final DefaultRedisScript<Long> RESERVE_SCRIPT =
            new DefaultRedisScript<>(RESERVE_SCRIPT_SOURCE, Long.class);

    private static final DefaultRedisScript<Long> COMPLETE_SCRIPT =
            new DefaultRedisScript<>(COMPLETE_SCRIPT_SOURCE, Long.class);

    private static final DefaultRedisScript<Long> RELEASE_SCRIPT =
            new DefaultRedisScript<>(RELEASE_SCRIPT_SOURCE, Long.class);

    private final StringRedisTemplate redisTemplate;

    public ReservationResult reserve(String txnId) {

        String key = KEY_PREFIX + txnId;
        String token = UUID.randomUUID().toString();

        Long result = redisTemplate.execute(
                RESERVE_SCRIPT,
                List.of(key),
                token,
                String.valueOf(RESERVATION_TTL.toSeconds())
        );

        if (result == null) {
            throw new IllegalStateException("Redis returned an empty reservation result");
        }

        return switch (result.intValue()) {
            case 1 -> ReservationResult.reserved(token);
            case 2 -> ReservationResult.inProgress();
            case 3 -> ReservationResult.completed();
            default -> throw new IllegalStateException(
                    "Unexpected Redis reservation result: " + result
            );
        };
    }

    public boolean markCompleted(String txnId, String reservationToken) {

        Long result = redisTemplate.execute(
                COMPLETE_SCRIPT,
                List.of(KEY_PREFIX + txnId),
                reservationToken,
                String.valueOf(COMPLETED_TTL.toSeconds())
        );

        return Long.valueOf(1).equals(result);
    }

    public boolean releaseReservation(String txnId, String reservationToken) {

        Long result = redisTemplate.execute(
                RELEASE_SCRIPT,
                List.of(KEY_PREFIX + txnId),
                reservationToken
        );

        return Long.valueOf(1).equals(result);
    }
}
