package com.rbdip.bookstore.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class CustomerNameMigrationTest {

    @Container
    private final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private DataSource dataSource;
    private JdbcTemplate jdbc;

    @BeforeEach
    void startWithLab2Schema() {
        dataSource = new DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        jdbc = new JdbcTemplate(dataSource);
        migrateTo("2");
    }

    @Test
    void keepsExistingOrdersAndBothVersionsCanWriteUntilContract() {
        long id = insertLegacy("  Мария\tде   ла Крус  ");
        jdbc.update("INSERT INTO orders (customer_id) VALUES (?)", id);
        long single = insertLegacy("Анна");

        migrateTo("3");
        long oldWriter = insertLegacy("Ivan Petrov");
        assertName(oldWriter, "Ivan", "Petrov");
        jdbc.update("UPDATE customers SET full_name = 'Ivan Sidorov' WHERE id = ?", oldWriter);
        assertName(oldWriter, "Ivan", "Sidorov");

        migrateTo("4");
        assertName(id, "Мария", "де ла Крус");
        assertName(single, "Анна", "");
        assertThat(readLegacy(id)).isEqualTo("  Мария\tде   ла Крус  ");
        long newWriter = jdbc.queryForObject("""
                INSERT INTO customers (first_name, last_name) VALUES ('Ada', 'Lovelace') RETURNING id
                """, Long.class);
        assertThat(readLegacy(newWriter)).isEqualTo("Ada Lovelace");
        jdbc.update("UPDATE customers SET last_name = '' WHERE id = ?", newWriter);
        assertThat(readLegacy(newWriter)).isEqualTo("Ada");
        long late = insertLegacy("John Smith");
        assertName(late, "John", "Smith");

        migrateTo("5");
        assertThat(jdbc.queryForObject("SELECT customer_id FROM orders", Long.class)).isEqualTo(id);
        assertName(id, "Мария", "де ла Крус");
        assertName(single, "Анна", "");
        assertName(oldWriter, "Ivan", "Sidorov");
        assertName(newWriter, "Ada", "");
        assertName(late, "John", "Smith");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO customers (first_name, last_name) VALUES ('Анна', '')"))
                .isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE customers SET last_name = NULL WHERE id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void migrateTo(String version) {
        Flyway.configure().dataSource(dataSource).target(version).load().migrate();
    }

    private long insertLegacy(String name) {
        return jdbc.queryForObject("INSERT INTO customers (full_name) VALUES (?) RETURNING id", Long.class, name);
    }

    private String readLegacy(long id) {
        return jdbc.queryForObject("SELECT full_name FROM customers WHERE id = ?", String.class, id);
    }

    private void assertName(long id, String first, String last) {
        assertThat(jdbc.queryForMap("SELECT first_name, last_name FROM customers WHERE id = ?", id))
                .containsEntry("first_name", first)
                .containsEntry("last_name", last);
    }
}
