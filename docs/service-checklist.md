
# TxnGuard – Service Development Checklist

## 1. Common Requirements (All Services)

- [ ] Spring Boot / Python application scaffold
- [ ] Environment-based configuration
- [ ] Health endpoint
- [ ] Prometheus metrics endpoint
- [ ] Structured JSON logging
- [ ] Trace ID and transaction ID propagation
- [ ] OpenTelemetry instrumentation
- [ ] Graceful shutdown
- [ ] Dockerfile
- [ ] Unit tests
- [ ] Integration tests
- [ ] README documentation
- [ ] GitHub Actions CI workflow

## 2. API Gateway

- [ ] Route configuration
- [ ] JWT validation using JWKS
- [ ] Role-based authorization
- [ ] Redis rate limiting
- [ ] Forward user identity headers
- [ ] Health and metrics endpoints

## 3. Auth Service

- [ ] User registration
- [ ] User authentication
- [ ] Password hashing
- [ ] RS256 JWT generation
- [ ] JWKS endpoint
- [ ] SYSTEM, ANALYST and ADMIN roles
- [ ] Flyway migrations
- [ ] Authentication tests

## 4. Ingestion Service

- [ ] Transaction REST endpoint
- [ ] JSON Schema validation
- [ ] Transaction ID validation
- [ ] Kafka producer
- [ ] transactions.raw publishing
- [ ] Idempotency handling
- [ ] Invalid message handling
- [ ] Producer integration tests

## 5. Rules Engine Service

- [ ] Kafka consumer
- [ ] Redis integration
- [ ] HIGH_VALUE rule
- [ ] HIGH_RISK_COUNTRY rule
- [ ] VELOCITY_COUNT rule
- [ ] VELOCITY_AMOUNT rule
- [ ] COUNTRY_CHANGE rule
- [ ] AMOUNT_SPIKE rule
- [ ] NEW_BENEFICIARY_HIGH_VALUE rule
- [ ] STRUCTURING rule
- [ ] Rule score calculation
- [ ] Rules evaluated Kafka producer
- [ ] Dead-letter queue handling

## 6. ML Scoring Service

- [ ] FastAPI scoring endpoint
- [ ] Feature preprocessing
- [ ] XGBoost model training
- [ ] Model persistence
- [ ] Fraud probability prediction
- [ ] Model versioning
- [ ] Prediction latency metrics
- [ ] Model tests

## 7. Decision Service

- [ ] Kafka consumer
- [ ] ML service integration
- [ ] Final score calculation
- [ ] APPROVE / REVIEW / BLOCK logic
- [ ] Hard override rules
- [ ] Rules-only fallback
- [ ] Decision persistence
- [ ] Outbox pattern
- [ ] Decision event publishing

## 8. Alert Service

- [ ] Decision event consumer
- [ ] Alert creation
- [ ] Alert resolution
- [ ] Analyst notes
- [ ] Alert status management
- [ ] Alert persistence
- [ ] Outbox pattern
- [ ] Alert event publishing

## 9. Query Service

- [ ] Decision event consumer
- [ ] Alert event consumer
- [ ] Read-model persistence
- [ ] Transaction search
- [ ] Alert search
- [ ] Filtering and pagination
- [ ] Dashboard APIs

## 10. Angular Dashboard

- [ ] Authentication screen
- [ ] Overview dashboard
- [ ] Transaction table
- [ ] Fraud alert list
- [ ] Transaction details
- [ ] Risk score visualization
- [ ] Alert investigation screen
- [ ] Analyst actions
- [ ] Role-based UI

## 11. Infrastructure

- [ ] Kafka KRaft
- [ ] Kafka UI
- [ ] Redis
- [ ] PostgreSQL
- [ ] Prometheus
- [ ] Grafana
- [ ] Jaeger
- [ ] Docker Compose
- [ ] Health checks
- [ ] Persistent volumes

## 12. Final Quality Gates

- [ ] All services build successfully
- [ ] All unit tests pass
- [ ] Integration tests pass
- [ ] Kafka topics verified
- [ ] JSON contracts validated
- [ ] Metrics visible in Prometheus
- [ ] Dashboards available in Grafana
- [ ] Distributed traces visible in Jaeger
- [ ] No secrets committed
- [ ] GitHub Actions workflows pass
