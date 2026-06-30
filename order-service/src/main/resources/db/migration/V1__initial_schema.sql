CREATE TABLE IF NOT EXISTS orders (
    id              UUID PRIMARY KEY,
    user_id         VARCHAR(255) NOT NULL,
    product_id      VARCHAR(255) NOT NULL,
    product_name    VARCHAR(255) NOT NULL,
    quantity        INTEGER NOT NULL,
    amount          NUMERIC(38,2) NOT NULL,
    status          VARCHAR(255) NOT NULL,
    idempotency_key VARCHAR(255) UNIQUE,
    settles_at      TIMESTAMP,
    created_at      TIMESTAMP,
    updated_at      TIMESTAMP
);

CREATE TABLE IF NOT EXISTS order_status_history (
    id          UUID PRIMARY KEY,
    order_id    UUID NOT NULL,
    from_status VARCHAR(255),
    to_status   VARCHAR(255) NOT NULL,
    reason      VARCHAR(255),
    changed_at  TIMESTAMP
);

CREATE TABLE IF NOT EXISTS outbox_events (
    id           UUID PRIMARY KEY,
    topic        VARCHAR(255) NOT NULL,
    aggregate_id VARCHAR(255) NOT NULL,
    payload      TEXT NOT NULL,
    published    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMP,
    published_at TIMESTAMP
);
