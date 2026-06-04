# OrderFlow — Event-Driven Order Processing System

A production-ready microservices backend built with **Java 17, Spring Boot 3, Apache Kafka, and PostgreSQL**, demonstrating the **Choreography-based Saga pattern** for distributed order processing.

---

## What Does This Project Do?

OrderFlow simulates a real-world e-commerce order processing system. When a user places an order:

1. The **Order Service** accepts the request, saves the order as `PENDING`, and publishes an `order.created` event to Kafka.
2. The **Inventory Service** consumes the event, checks stock availability, reserves the units if available, and publishes either `order.confirmed` or `order.failed`.
3. The **Order Service** consumes the result and updates the order status to `CONFIRMED` or `FAILED`.
4. The **Notification Service** also consumes the result and stores a user-facing notification message.

The entire flow is **asynchronous and event-driven** — services never call each other directly. They only communicate through Kafka topics.

---

## Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                         Client / Dashboard                      │
│                      (Next.js · port 3000)                      │
└───────────────────────────┬─────────────────────────────────────┘
                            │ REST
                            ▼
┌──────────────────────────────────────────────────────┐
│               order-service  (port 8080)             │
│  POST /api/orders  GET /api/orders  GET /api/orders/:id │
│  PostgreSQL: order_db                                │
│  Kafka Producer → order.created                      │
│  Kafka Consumer ← order.confirmed, order.failed      │
└────────────────────────┬─────────────────────────────┘
                         │ Kafka
              ┌──────────┴──────────┐
              ▼                     ▼
┌─────────────────────┐   ┌─────────────────────────┐
│  inventory-service  │   │  notification-service   │
│  (port 8081)        │   │  (port 8082)            │
│  PostgreSQL:        │   │  PostgreSQL:            │
│    inventory_db     │   │    notification_db      │
│  Consumer:          │   │  Consumer:              │
│    order.created    │   │    order.confirmed      │
│  Producer:          │   │    order.failed         │
│    order.confirmed  │   │  GET /api/notifications │
│    order.failed     │   └─────────────────────────┘
└─────────────────────┘

Observability: Prometheus (9090) + Grafana (3001)
```

### Kafka Topics

| Topic | Producer | Consumers |
|---|---|---|
| `order.created` | order-service | inventory-service, notification-service |
| `order.confirmed` | inventory-service | order-service, notification-service |
| `order.failed` | inventory-service | order-service, notification-service |
| `order.created.DLT` | Spring Kafka (auto) | logged for ops alerting |

### Order Lifecycle

```
POST /api/orders
      │
      ▼
  PENDING ──── order.created ──►  inventory check
                                       │
                          ┌────────────┴────────────┐
                     stock ok?                  stock empty?
                          │                          │
                   order.confirmed             order.failed
                          │                          │
                      CONFIRMED                   FAILED
```

---

## Tech Stack

| Layer | Technology | Why |
|---|---|---|
| Language | Java 17 | LTS, strong typing, mature ecosystem |
| Framework | Spring Boot 3.2 | Industry standard for Java microservices, auto-configuration, built-in DI |
| Messaging | Apache Kafka | Durable, high-throughput event streaming; decouples services at scale |
| Database | PostgreSQL | ACID-compliant relational DB; each service owns its own database |
| ORM | Spring Data JPA + Hibernate | Eliminates boilerplate SQL, type-safe queries |
| Containerisation | Docker + Docker Compose | Reproducible local setup; mirrors prod deployment |
| Observability | Prometheus + Grafana | Scrapes `/actuator/prometheus` from all services; dashboards for order metrics |
| API Docs | Springdoc OpenAPI (Swagger UI) | Auto-generated, explorable API documentation at `/swagger-ui.html` |
| Frontend | Next.js 15 + Tailwind CSS | Fast dashboard, live polling, minimal setup |

---

## Running Locally

**Prerequisites:** Docker Desktop

```bash
git clone <repo-url>
cd orderflow
docker compose up --build
```

| Service | URL |
|---|---|
| Dashboard | http://localhost:3000 |
| Order API + Swagger | http://localhost:8080/swagger-ui.html |
| Inventory API | http://localhost:8081/api/inventory |
| Notifications API | http://localhost:8082/api/notifications |
| Grafana | http://localhost:3001 (admin / admin) |
| Prometheus | http://localhost:9090 |

### Quick Test via curl

```bash
# 1. Place an order
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{"userId":"user-1","productId":"PROD-001","quantity":2}'

# 2. Check order status (wait ~1-2s for Kafka processing)
curl http://localhost:8080/api/orders

# 3. Check inventory — stock should have decreased
curl http://localhost:8081/api/inventory

# 4. Check notifications
curl http://localhost:8082/api/notifications

# 5. Test failure — request more than available stock
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{"userId":"user-1","productId":"PROD-005","quantity":999}'
```

---

## Interview Q&A

### What problem does this project solve?

In a monolithic system, order processing is a single synchronous transaction. If it's slow, everything waits. If it fails, you roll back everything. At scale (thousands of orders/minute), this becomes a bottleneck.

This project solves it with **event-driven microservices**: each service does one thing, communicates asynchronously via Kafka, and can scale independently. An order can be placed in milliseconds — the actual processing (inventory check, notification) happens asynchronously in the background.

---

### What is the Saga Pattern and how did you implement it?

The **Saga pattern** manages distributed transactions across multiple services that each have their own database. Since you can't run a single ACID transaction across service boundaries, Sagas break it into a sequence of local transactions, each publishing an event that triggers the next step.

I implemented the **Choreography-based Saga** (no central orchestrator):
- Each service listens for events and reacts by doing its local transaction + publishing the next event.
- Failure is handled by publishing a compensating event (`order.failed`) that triggers rollback-like actions downstream.
- This is simpler than orchestration for small service counts and avoids a single point of failure.

---

### How does Kafka fit in here? What's a consumer group?

Kafka is a distributed event streaming platform. Producers write messages to **topics** (like queues), and consumers read from them.

In this project:
- `order-service` **produces** to `order.created` when an order is placed.
- `inventory-service` and `notification-service` **consume** from `order.created` independently.

Each service has its own **consumer group** (`inventory-service-group`, `notification-service-group`). Kafka tracks the offset per group, so both services get every message independently — even though they read the same topic. If I scaled inventory-service to 3 instances, Kafka would distribute the 3 partitions across them automatically.

---

### What is a Dead Letter Queue (DLQ) and why is it important?

A DLQ is a topic where messages go when they can't be processed after multiple retries.

Without a DLQ, a poison pill message (one that always throws an exception) would block a Kafka partition indefinitely — preventing all subsequent messages from being processed.

In this project:
- Spring Kafka's `DefaultErrorHandler` retries failed messages **3 times** with **exponential backoff** (1s → 2s → 4s).
- After 3 failures, the message is sent to the `.DLT` topic (e.g., `order.created.DLT`).
- This keeps the main consumer healthy while preserving the failed message for inspection/reprocessing.

---

### How did you ensure idempotency?

Idempotency means processing the same message twice has no additional side effect. In distributed systems, message redelivery is guaranteed to happen eventually (Kafka at-least-once delivery).

In the inventory service, the `processOrder` method is wrapped in `@Transactional`. Because stock deduction and event publishing happen atomically within the local transaction, and Kafka's consumer group tracks offsets post-commit, duplicate processing is avoided in the happy path.

For a production system, I would add an explicit processed-order ID check in a separate table to handle edge cases like consumer restarts mid-commit.

---

### What was the hardest part of the project?

Two things:

**1. Wiring the DLQ correctly.** Spring Kafka's `DefaultErrorHandler` with `DeadLetterPublishingRecoverer` requires that the `KafkaTemplate` bean type matches the message type. Getting the generic types right (`KafkaTemplate<String, OrderEvent>`) and ensuring the error handler was registered with the `ConcurrentKafkaListenerContainerFactory` took debugging — the default auto-configuration doesn't wire them together automatically.

**2. Service startup ordering.** Kafka and Postgres take 15-30 seconds to be ready inside Docker. Spring Boot tries to connect at startup. I solved this with Docker Compose `healthcheck` conditions on each dependency — services only start after Kafka's broker API is reachable and Postgres passes `pg_isready`. This made the system reliably boot in the correct order without manual intervention.

---

### What did you learn from this project?

1. **Eventual consistency is a trade-off, not a flaw.** In distributed systems, you trade strong ACID guarantees for availability and scalability. The order shows `PENDING` briefly before becoming `CONFIRMED` — that's intentional, not a bug.

2. **Kafka is not a replacement for a database.** Topics are append-only logs, not queryable stores. The right model is: Kafka for events, PostgreSQL for state.

3. **Service boundaries matter.** Putting too much in one service defeats the purpose of microservices. Putting too little creates a distributed monolith with network overhead. The right cut is around bounded contexts — I split by `Order`, `Inventory`, and `Notification`.

4. **Observability is not optional.** Without Prometheus + Grafana, you'd have no visibility into which service is lagging. Adding `/actuator/prometheus` to all three services was 2 lines of config and gives you CPU, JVM heap, Kafka consumer lag, and HTTP request metrics for free.

---

### How would you scale this in production?

1. **Kafka partitions:** Increase partitions on `order.created` from 3 to 30+. Scale inventory-service to 30 replicas — Kafka distributes one partition per consumer instance, giving true horizontal scaling.
2. **Database:** Move each service to its own RDS/Cloud SQL instance. Add read replicas for the orders table if the GET endpoint becomes a bottleneck.
3. **Idempotency table:** Add a `processed_events` table in inventory-service to make event processing fully idempotent across any failure scenario.
4. **Schema registry:** Use Confluent Schema Registry + Avro instead of JSON serialization to enforce event schemas and prevent breaking changes.
5. **Kubernetes:** Replace Docker Compose with Helm charts + Kubernetes (mirroring what I did at Groww). Add HPA (Horizontal Pod Autoscaler) based on Kafka consumer lag.

---

### What would you add next?

- **Redis caching** for product price lookups (avoid DB hit per order)
- **JWT authentication** on the order-service API
- **Outbox pattern** to guarantee exactly-once event publishing (eliminate the small window where the DB commits but Kafka publish fails)
- **gRPC** between inventory-service and a future payment-service for low-latency internal calls
- **CI/CD pipeline** with GitHub Actions: build → test → push Docker image → deploy

---

## Project Structure

```
orderflow/
├── docker-compose.yml              # Full stack: infra + services
├── infra/
│   ├── init-db.sql                 # Creates order_db, inventory_db, notification_db
│   ├── prometheus/prometheus.yml   # Scrape configs for all 3 services
│   └── grafana/provisioning/       # Auto-provisions Prometheus datasource
├── order-service/                  # Spring Boot — REST API + Kafka producer/consumer
├── inventory-service/              # Spring Boot — Kafka consumer + stock management
├── notification-service/           # Spring Boot — Kafka consumer + notification history
└── frontend/                       # Next.js 15 + Tailwind — live dashboard
```
