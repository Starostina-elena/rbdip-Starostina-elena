package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

class OrderListingTest extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @ParameterizedTest
    @ValueSource(ints = {5, 50})
    void loadsCustomersAndAllItemsInOneQuery(int count) {
        jdbcTemplate.update("INSERT INTO products (name, price) VALUES ('Java', 20), ('SQL', 30)");
        jdbcTemplate.update("""
                INSERT INTO customers (first_name, last_name)
                SELECT 'Reader', n::text FROM generate_series(1, ?) AS n
                """, count);
        jdbcTemplate.update("INSERT INTO orders (customer_id) SELECT id FROM customers ORDER BY id");
        jdbcTemplate.update("""
                INSERT INTO order_items (order_id, product_id, quantity)
                SELECT o.id, line.product_id, line.quantity FROM orders o
                CROSS JOIN (VALUES (1, 1, 2), (2, 2, 1), (3, 1, 3)) AS line(pos, product_id, quantity)
                ORDER BY o.id, line.pos
                """);

        var stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        var response = restTemplate.getForEntity("/orders", JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
        JsonNode orders = response.getBody();
        assertThat(orders.size()).isEqualTo(count);
        for (int i = 0; i < count; i++) {
            JsonNode order = orders.get(i);
            assertThat(order.path("customerFullName").asText()).isEqualTo("Reader " + (i + 1));
            assertThat(order.path("items").size()).isEqualTo(3);
            assertThat(order.at("/items/0/productName").asText()).isEqualTo("Java");
            assertThat(order.at("/items/0/quantity").asInt()).isEqualTo(2);
            assertThat(order.at("/items/1/productName").asText()).isEqualTo("SQL");
            assertThat(order.at("/items/2/quantity").asInt()).isEqualTo(3);
        }
    }

    @Test
    void savesRepeatedProductsAsSeparateLinesInRequestOrder() {
        jdbcTemplate.update("INSERT INTO products (name, price) VALUES ('Java', 20), ('SQL', 30)");
        var request = new CreateOrderRequest("Анна", "Москва", null, "regular", null, List.of(
                new CreateOrderRequest.Item(2L, 3),
                new CreateOrderRequest.Item(1L, null),
                new CreateOrderRequest.Item(2L, 1)));

        var created = restTemplate.postForEntity("/orders", request, JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode orders = restTemplate.getForObject("/orders", JsonNode.class);

        assertThat(orders.size()).isEqualTo(1);
        assertThat(orders.at("/0/id")).isEqualTo(created.getBody().path("id"));
        JsonNode items = orders.at("/0/items");
        assertThat(items.size()).isEqualTo(3);
        assertThat(items.at("/0/productName").asText()).isEqualTo("SQL");
        assertThat(items.at("/0/quantity").asInt()).isEqualTo(3);
        assertThat(items.at("/1/productName").asText()).isEqualTo("Java");
        assertThat(items.at("/1/quantity").asInt()).isEqualTo(1);
        assertThat(items.at("/2/productName").asText()).isEqualTo("SQL");
        assertThat(items.at("/2/quantity").asInt()).isEqualTo(1);
    }

    @Test
    void includesAnExistingOrderWithNoItems() {
        jdbcTemplate.update("INSERT INTO customers (first_name, last_name) VALUES ('Анна', '')");
        jdbcTemplate.update("INSERT INTO orders (customer_id) VALUES (1)");

        JsonNode orders = restTemplate.getForObject("/orders", JsonNode.class);

        assertThat(orders.size()).isEqualTo(1);
        assertThat(orders.at("/0/items").isArray()).isTrue();
        assertThat(orders.at("/0/items").size()).isZero();
    }
}
