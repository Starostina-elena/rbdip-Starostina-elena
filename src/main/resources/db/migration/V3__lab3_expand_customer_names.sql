-- Старое приложение пока читает и записывает full_name.
ALTER TABLE customers
    ADD COLUMN first_name VARCHAR(255),
    ADD COLUMN last_name VARCHAR(255),
    ADD CONSTRAINT customers_first_name_present CHECK (first_name IS NOT NULL) NOT VALID,
    ADD CONSTRAINT customers_last_name_present CHECK (last_name IS NOT NULL) NOT VALID;

CREATE FUNCTION lab3_sync_customer_name() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    normalized TEXT;
BEGIN
    -- Сохраняем исходную строку для точного поиска из старой версии приложения.
    IF NEW.full_name IS NOT NULL AND
       (TG_OP = 'INSERT' OR NEW.full_name IS DISTINCT FROM OLD.full_name
        OR NEW.first_name IS NULL OR NEW.last_name IS NULL) THEN
        normalized := btrim(regexp_replace(NEW.full_name, '[[:space:]]+', ' ', 'g'));
        NEW.first_name := split_part(normalized, ' ', 1);
        NEW.last_name := substr(normalized, char_length(NEW.first_name) + 2);
    ELSIF TG_OP = 'INSERT' OR NEW.first_name IS DISTINCT FROM OLD.first_name
                          OR NEW.last_name IS DISTINCT FROM OLD.last_name THEN
        NEW.full_name := concat_ws(' ', NEW.first_name, NULLIF(NEW.last_name, ''));
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER lab3_sync_customer_name
    BEFORE INSERT OR UPDATE ON customers
    FOR EACH ROW EXECUTE FUNCTION lab3_sync_customer_name();
