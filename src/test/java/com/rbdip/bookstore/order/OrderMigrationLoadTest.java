package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@DirtiesContext
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {"spring.flyway.target=4",
                  "spring.jpa.properties.hibernate.generate_statistics=false"})
class OrderMigrationLoadTest {

  private static final Logger LOGGER =
      LoggerFactory.getLogger(OrderMigrationLoadTest.class);
  private static final int WARMUP_REQUESTS = 10;

  @Container
  static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
  }

  @Autowired private TestRestTemplate http;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private DataSource dataSource;

  private final AtomicBoolean running = new AtomicBoolean(true);
  private final CountDownLatch ready = new CountDownLatch(2);

  @Test
  @Timeout(60)
  void servesOrdersWhileFlywayDropsFullName() throws Exception {
    var requests = new SimpleClientHttpRequestFactory();
    requests.setConnectTimeout(5000);
    requests.setReadTimeout(10000);
    http.getRestTemplate().setRequestFactory(requests);

    jdbc.update("INSERT INTO products (name, price) VALUES ('Java', 40)");
    jdbc.update("INSERT INTO customers (full_name, address) VALUES ('Anna " +
                "Sidorova', 'SPb')");
    placeOrder(0);
    assertThat(
        jdbc.queryForObject("SELECT full_name FROM customers", String.class))
        .isEqualTo("Anna Sidorova");

    Flyway contract =
        Flyway.configure().dataSource(dataSource).target("5").load();
    try (var pool = Executors.newFixedThreadPool(2)) {
      var reads = pool.submit(() -> repeat(i -> listOrders()));
      var writes = pool.submit(() -> repeat(this::placeOrder));
      try {
        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        assertThat(contract.migrate().migrationsExecuted).isEqualTo(1);
      } finally {
        running.set(false);
      }
      int getCount = reads.get(15, TimeUnit.SECONDS);
      int postCount = writes.get(15, TimeUnit.SECONDS);
      placeOrder(0);
      assertThat(listOrders()).isEqualTo(postCount + 2);
      assertThat(
          jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class))
          .isEqualTo(postCount + 1);
      LOGGER.info(
          "V4 -> V5: успешно выполнено GET /orders = {}, POST /orders = {}",
          getCount, postCount);
    }
  }

  private int repeat(IntConsumer request) {
    int count = 0;
    try {
      while (count < WARMUP_REQUESTS) {
        request.accept(++count);
      }
    } finally {
      ready.countDown();
    }
    do {
      request.accept(++count);
    } while (running.get());
    return count;
  }

  private void placeOrder(int number) {
    String phone = number == 0 ? null : "test-" + number;
    var request =
        new CreateOrderRequest("Anna  Sidorova", "SPb", phone, "regular", null,
                               List.of(new CreateOrderRequest.Item(1L, 2)));
    var response = http.postForEntity("/orders", request, JsonNode.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody().path("id").isIntegralNumber()).isTrue();
  }

  private int listOrders() {
    var response = http.getForEntity("/orders", JsonNode.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode orders = response.getBody();
    assertThat(orders.isArray()).isTrue();
    assertThat(orders.size()).isPositive();
    for (JsonNode order : orders) {
      assertThat(order.path("customerFullName").asText())
          .isEqualTo("Anna Sidorova");
      assertThat(order.at("/items/0/quantity").asInt()).isEqualTo(2);
    }
    return orders.size();
  }
}
