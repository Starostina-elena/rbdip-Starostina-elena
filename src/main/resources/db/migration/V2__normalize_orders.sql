CREATE TABLE customers (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(255) NOT NULL,
    address VARCHAR(500),
    phone VARCHAR(50),
    UNIQUE NULLS NOT DISTINCT (full_name, address, phone)
);

-- Заказы с одинаковыми контактами относятся к одному клиенту, в том числе без телефона.
INSERT INTO customers (full_name, address, phone)
SELECT DISTINCT customer_full_name, customer_address, customer_phone
FROM orders;

ALTER TABLE orders ADD COLUMN customer_id BIGINT;

UPDATE orders o
SET customer_id = c.id
FROM customers c
WHERE c.full_name = o.customer_full_name
  AND c.address IS NOT DISTINCT FROM o.customer_address
  AND c.phone IS NOT DISTINCT FROM o.customer_phone;

ALTER TABLE orders
    ALTER COLUMN customer_id SET NOT NULL,
    ADD CONSTRAINT fk_orders_customer FOREIGN KEY (customer_id) REFERENCES customers(id);

-- В V1 у позиции сохранены только название и цена. Если в каталоге есть
-- несколько совпадений, исходный идентификатор однозначно восстановить нельзя.
DO $$
DECLARE
    ambiguous_item_id BIGINT;
BEGIN
    SELECT i.id INTO ambiguous_item_id
    FROM order_items i
    JOIN products p ON p.name = i.product_name AND p.price = i.product_price
    GROUP BY i.id
    HAVING COUNT(*) > 1
    ORDER BY i.id
    LIMIT 1;

    IF FOUND THEN
        RAISE EXCEPTION 'Multiple products match order_items.id=% by name and price', ambiguous_item_id
            USING HINT = 'Resolve the duplicate products before retrying the migration.';
    END IF;
END $$;

-- Восстанавливаем отсутствующие в каталоге пары (название, цена) из старых заказов.
INSERT INTO products (name, price)
SELECT product_name, product_price FROM order_items
EXCEPT
SELECT name, price FROM products;

ALTER TABLE order_items ADD COLUMN product_id BIGINT;

UPDATE order_items i
SET product_id = p.id
FROM products p
WHERE p.name = i.product_name AND p.price = i.product_price;

ALTER TABLE order_items
    ALTER COLUMN product_id SET NOT NULL,
    ADD CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products(id);

CREATE INDEX idx_orders_customer_id ON orders(customer_id);
CREATE INDEX idx_order_items_order_id ON order_items(order_id);
CREATE INDEX idx_order_items_product_id ON order_items(product_id);

ALTER TABLE orders
    DROP COLUMN customer_full_name,
    DROP COLUMN customer_address,
    DROP COLUMN customer_phone;

ALTER TABLE order_items
    DROP COLUMN product_name,
    DROP COLUMN product_price;
