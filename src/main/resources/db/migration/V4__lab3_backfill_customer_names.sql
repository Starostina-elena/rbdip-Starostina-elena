-- Триггер из V3 применяет к старым строкам те же правила, что и при INSERT.
UPDATE customers
SET full_name = full_name
WHERE first_name IS NULL OR last_name IS NULL;

-- Выполняем проверку до удаления старого поля, пока приложение работает с full_name.
ALTER TABLE customers VALIDATE CONSTRAINT customers_first_name_present;
ALTER TABLE customers VALIDATE CONSTRAINT customers_last_name_present;

-- Старая уникальность по full_name нужна до окончания работы старых экземпляров.
CREATE UNIQUE INDEX customers_name_contacts_key
    ON customers (first_name, last_name, address, phone) NULLS NOT DISTINCT;
