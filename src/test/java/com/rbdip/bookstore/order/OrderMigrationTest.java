package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class OrderMigrationTest {

    @Container
    private final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private DataSource dataSource;
    private JdbcTemplate jdbc;

    @BeforeEach
    void createOriginalSchema() {
        dataSource = new DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        jdbc = new JdbcTemplate(dataSource);
        migrateTo("1");
    }

    @Test
    void migratesExistingOrdersAndReusesCustomersAndProducts() {
        jdbc.update("""
                INSERT INTO orders (customer_full_name, customer_address, customer_phone)
                VALUES ('Анна', 'Москва', NULL), ('Анна', 'Москва', NULL),
                       ('Анна', 'Москва', '123'), ('Анна', NULL, NULL)
                """);
        jdbc.update("INSERT INTO products (name, price) VALUES ('Java', 30), ('Java', 40)");
        jdbc.update("""
                INSERT INTO order_items (order_id, product_name, product_price, quantity)
                VALUES (1, 'Java', 40, 2), (1, 'SQL', 25, 1),
                       (2, 'SQL', 25, 3), (3, 'Java', 30, 1)
                """);

        migrateTo("2");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForList("""
                SELECT c.full_name || '/' || COALESCE(c.address, '-') || '/' || COALESCE(c.phone, '-')
                FROM orders o JOIN customers c ON c.id = o.customer_id ORDER BY o.id
                """, String.class))
                .containsExactly("Анна/Москва/-", "Анна/Москва/-", "Анна/Москва/123", "Анна/-/-");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForList("""
                SELECT i.order_id || '/' || p.name || '/' || p.price || '/' || i.quantity
                FROM order_items i JOIN products p ON p.id = i.product_id ORDER BY i.id
                """, String.class))
                .containsExactly("1/Java/40.00/2", "1/SQL/25.00/1", "2/SQL/25.00/3", "3/Java/30.00/1");
        assertThatThrownBy(() -> jdbc.update("UPDATE orders SET customer_id = -1"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE order_items SET product_id = -1"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rollsBackWhenTwoProductsMatchTheSameLegacyItem() {
        jdbc.update("INSERT INTO orders (customer_full_name) VALUES ('Анна')");
        jdbc.update("INSERT INTO products (name, price) VALUES ('Java', 40), ('Java', 40)");
        jdbc.update("INSERT INTO order_items (order_id, product_name, product_price) VALUES (1, 'Java', 40)");

        assertThatThrownBy(() -> migrateTo("2"))
                .isInstanceOf(FlywayException.class)
                .hasStackTraceContaining("Multiple products match order_items.id=1");

        assertThat(jdbc.queryForObject("SELECT product_name FROM order_items", String.class)).isEqualTo("Java");
        assertThat(jdbc.queryForObject("SELECT customer_full_name FROM orders", String.class)).isEqualTo("Анна");
        assertThat(jdbc.queryForObject("SELECT to_regclass('customers')::text", String.class)).isNull();
    }

    private void migrateTo(String version) {
        Flyway.configure().dataSource(dataSource).target(version).load().migrate();
    }
}
