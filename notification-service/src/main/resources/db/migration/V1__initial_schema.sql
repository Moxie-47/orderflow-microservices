CREATE TABLE IF NOT EXISTS notifications (
    id         UUID PRIMARY KEY,
    order_id   UUID NOT NULL,
    user_id    VARCHAR(255) NOT NULL,
    type       VARCHAR(255) NOT NULL,
    message    VARCHAR(512) NOT NULL,
    "read"     BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP
);
