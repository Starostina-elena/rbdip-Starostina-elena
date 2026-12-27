package com.rbdip.bookstore.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.rbdip.bookstore.purchase.PurchaseLookup;
import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

class ReviewApiTest extends AbstractIntegrationTest {

    @Autowired
    private PurchaseLookup purchaseLookup;

    @BeforeEach
    void createProducts() {
        jdbcTemplate.update("INSERT INTO products (name, price) VALUES ('Java', 20), ('SQL', 30)");
    }

    @Test
    void matchesBothAuthorAndProductAcrossDifferentOrders() {
        order("Anna de Vries", 1L);
        order("Ivan Petrov", 2L);

        assertThat(purchaseLookup.hasMatchingOrder(1L, "Anna  de Vries")).isTrue();
        assertThat(purchaseLookup.hasMatchingOrder(2L, "Ivan Petrov")).isTrue();
        assertThat(purchaseLookup.hasMatchingOrder(2L, "Anna de Vries")).isFalse();
        assertThat(purchaseLookup.hasMatchingOrder(1L, "Ivan Petrov")).isFalse();
        assertThat(purchaseLookup.hasMatchingOrder(1L, null)).isFalse();
        assertThat(purchaseLookup.hasMatchingOrder(1L, " ")).isFalse();
    }

    @Test
    void keepsReviewsSeparateByProductAndAllowsAnonymousReviews() {
        order("Anna Sidorova", 1L);
        postReview(1L, Map.of("authorName", "Anna Sidorova", "rating", 5, "comment", "Useful"));
        postReview(2L, Map.of("rating", 4));

        JsonNode first = restTemplate.getForObject("/products/1/reviews", JsonNode.class);
        assertThat(first.size()).isEqualTo(1);
        assertThat(first.at("/0/authorName").asText()).isEqualTo("Anna Sidorova");
        assertThat(first.at("/0/rating").asInt()).isEqualTo(5);
        assertThat(first.at("/0/comment").asText()).isEqualTo("Useful");

        JsonNode second = restTemplate.getForObject("/products/2/reviews", JsonNode.class);
        assertThat(second.size()).isEqualTo(1);
        assertThat(second.at("/0/authorName").asText()).isEqualTo("anonymous");
        assertThat(second.at("/0/comment").textValue()).isEmpty();
    }

    @Test
    void acceptsReviewWithoutMatchingOrder() {
        postReview(1L, Map.of("authorName", "Ирина", "rating", 4));
        JsonNode reviews = restTemplate.getForObject("/products/1/reviews", JsonNode.class);
        assertThat(reviews.at("/0/authorName").asText()).isEqualTo("Ирина");
    }

    private void order(String customer, long productId) {
        var request = Map.of("customerFullName", customer, "customerAddress", "SPb",
                "items", List.of(Map.of("productId", productId, "quantity", 1)));
        var response = restTemplate.postForEntity("/orders", request, JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    private void postReview(long productId, Map<String, Object> review) {
        var response = restTemplate.postForEntity("/products/{id}/reviews", review, JsonNode.class, productId);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().path("id").isIntegralNumber()).isTrue();
    }
}
