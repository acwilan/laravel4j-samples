CREATE TABLE products (
    sku text PRIMARY KEY,
    product_name text NOT NULL,
    stock integer NOT NULL CHECK (stock >= 0)
);

CREATE TABLE orders (
    order_ref text PRIMARY KEY
);

CREATE TABLE order_lines (
    order_ref text NOT NULL REFERENCES orders (order_ref),
    sku text NOT NULL REFERENCES products (sku),
    quantity integer NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (order_ref, sku)
);
