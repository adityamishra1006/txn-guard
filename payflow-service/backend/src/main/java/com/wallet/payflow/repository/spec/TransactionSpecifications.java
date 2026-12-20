package com.wallet.payflow.repository.spec;

import com.wallet.payflow.entity.Transaction;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.UUID;

public class TransactionSpecifications {

    public static Specification<Transaction> involvesWallet(UUID walletId) {
        return (root, query, cb) -> cb.or(
                cb.equal(root.get("sourceWallet").get("id"), walletId),
                cb.equal(root.get("destWallet").get("id"), walletId)
        );
    }

    public static Specification<Transaction> hasType(Transaction.Type type) {
        return (root, query, cb) ->
                type == null ? cb.conjunction() : cb.equal(root.get("type"), type);
    }

    public static Specification<Transaction> hasStatus(Transaction.Status status) {
        return (root, query, cb) ->
                status == null ? cb.conjunction() : cb.equal(root.get("status"), status);
    }

    public static Specification<Transaction> createdAfter(LocalDateTime from) {
        return (root, query, cb) ->
                from == null ? cb.conjunction() : cb.greaterThanOrEqualTo(root.get("createdAt"), from);
    }

    public static Specification<Transaction> createdBefore(LocalDateTime to) {
        return (root, query, cb) ->
                to == null ? cb.conjunction() : cb.lessThanOrEqualTo(root.get("createdAt"), to);
    }
}