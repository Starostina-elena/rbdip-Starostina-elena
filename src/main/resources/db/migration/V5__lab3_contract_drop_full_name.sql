-- Применять, когда все экземпляры приложения уже перешли на first_name и last_name.
SET LOCAL lock_timeout = '5s';

-- Проверки из V4 позволяют установить NOT NULL без повторного сканирования данных.
ALTER TABLE customers
    ALTER COLUMN first_name SET NOT NULL,
    ALTER COLUMN last_name SET NOT NULL,
    ADD CONSTRAINT customers_name_contacts_key UNIQUE USING INDEX customers_name_contacts_key;

DROP TRIGGER lab3_sync_customer_name ON customers;
DROP FUNCTION lab3_sync_customer_name();

-- Вместе с full_name PostgreSQL удалит старое ограничение уникальности из V2.
ALTER TABLE customers
    DROP CONSTRAINT customers_first_name_present,
    DROP CONSTRAINT customers_last_name_present,
    DROP COLUMN full_name;
