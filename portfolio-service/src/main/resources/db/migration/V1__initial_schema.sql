CREATE TABLE IF NOT EXISTS wallet (
    user_id          VARCHAR(255) PRIMARY KEY,
    balance          NUMERIC(38,2) NOT NULL,
    reserved_balance NUMERIC(38,2) NOT NULL DEFAULT 0,
    updated_at       TIMESTAMP
);

CREATE TABLE IF NOT EXISTS holdings (
    id            UUID PRIMARY KEY,
    user_id       VARCHAR(255) NOT NULL,
    symbol        VARCHAR(255) NOT NULL,
    name          VARCHAR(255) NOT NULL,
    quantity      INTEGER NOT NULL,
    avg_buy_price NUMERIC(38,2) NOT NULL,
    updated_at    TIMESTAMP,
    UNIQUE (user_id, symbol)
);

CREATE TABLE IF NOT EXISTS transactions (
    id            UUID PRIMARY KEY,
    user_id       VARCHAR(255) NOT NULL,
    type          VARCHAR(255) NOT NULL,
    amount        NUMERIC(38,2) NOT NULL,
    balance_after NUMERIC(38,2) NOT NULL,
    ref_order_id  UUID,
    description   VARCHAR(255),
    created_at    TIMESTAMP
);
