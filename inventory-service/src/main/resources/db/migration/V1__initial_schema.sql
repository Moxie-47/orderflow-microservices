CREATE TABLE IF NOT EXISTS products (
    id                  VARCHAR(255) PRIMARY KEY,
    name                VARCHAR(255) NOT NULL,
    price               NUMERIC(38,2) NOT NULL,
    available_quantity  INTEGER NOT NULL
);
