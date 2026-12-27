package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class OrderNormalizationTest extends AbstractIntegrationTest {

    @Test
    void repeatedOrdersReuseContactsAndKeepTheSelectedProductId() {
        jdbcTemplate.update("INSERT INTO products (name, price) VALUES ('Java', 40), ('Java', 40)");

        placeOrder(null, 2L);
        placeOrder(null, 1L);
        placeOrder("123", 2L);

        List<Long> customers = jdbcTemplate.queryForList("SELECT customer_id FROM orders ORDER BY id", Long.class);
        assertThat(customers).hasSize(3);
        assertThat(customers.get(0)).isEqualTo(customers.get(1)).isNotEqualTo(customers.get(2));
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForList("SELECT product_id FROM order_items ORDER BY id", Long.class))
                .containsExactly(2L, 1L, 2L);

        var orders = restTemplate.getForEntity("/orders", List.class);
        assertThat(orders.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(orders.getBody()).hasSize(3);
        Map<?, ?> order = (Map<?, ?>) orders.getBody().getFirst();
        assertThat(order.get("customerFullName")).isEqualTo("Анна");
        assertThat(order.get("items")).isEqualTo(List.of(Map.of("productName", "Java", "quantity", 2)));
    }

    private void placeOrder(String phone, Long productId) {
        var request = new CreateOrderRequest("Анна", "Москва", phone, "regular", null,
                List.of(new CreateOrderRequest.Item(productId, 2)));
        var response = restTemplate.postForEntity("/orders", request, Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }
}
