#!/bin/bash
set -e

BOOTSTRAP_SERVER="${KAFKA_BOOTSTRAP_SERVER:-localhost:9092}"

TOPICS=(
  "transactions.raw"
  "transactions.validated"
  "transactions.rules-evaluated"
  "transactions.decisions"
  "alerts.events"
  "transactions.dlq"
)

for topic in "${TOPICS[@]}"; do
  /opt/kafka/bin/kafka-topics.sh \
    --bootstrap-server "$BOOTSTRAP_SERVER" \
    --create \
    --if-not-exists \
    --topic "$topic" \
    --partitions 3 \
    --replication-factor 1
done

/opt/kafka/bin/kafka-configs.sh \
  --bootstrap-server "$BOOTSTRAP_SERVER" \
  --entity-type topics \
  --entity-name transactions.decisions \
  --alter --add-config retention.ms=-1

/opt/kafka/bin/kafka-configs.sh \
  --bootstrap-server "$BOOTSTRAP_SERVER" \
  --entity-type topics \
  --entity-name alerts.events \
  --alter --add-config retention.ms=-1

echo "TxnGuard Kafka topics initialized."
