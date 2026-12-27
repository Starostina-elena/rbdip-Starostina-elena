package com.rbdip.bookstore.customer;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.regex.Pattern;

@Embeddable
public record CustomerName(
        @Column(name = "first_name", nullable = false) String firstName,
        @Column(name = "last_name", nullable = false) String lastName) {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    // Как в V3: первое слово — имя, остальная часть строки — фамилия.
    public static CustomerName parse(String fullName) {
        String normalized = WHITESPACE.matcher(fullName).replaceAll(" ").trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("customerFullName is required");
        }
        String[] parts = normalized.split(" ", 2);
        return new CustomerName(parts[0], parts.length == 1 ? "" : parts[1]);
    }

    public String fullName() {
        return lastName.isEmpty() ? firstName : firstName + " " + lastName;
    }
}
