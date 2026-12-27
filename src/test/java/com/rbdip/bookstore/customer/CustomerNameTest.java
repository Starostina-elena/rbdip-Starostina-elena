package com.rbdip.bookstore.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CustomerNameTest {

    @ParameterizedTest
    @CsvSource({
        "Ivan Petrov, Ivan, Petrov, Ivan Petrov",
        "'  Анна  ', Анна, '', Анна",
        "' Мария   де  ла Крус ', Мария, де ла Крус, Мария де ла Крус",
        "'Жан-Поль Сартр', Жан-Поль, Сартр, Жан-Поль Сартр"
    })
    void splitsAtFirstWordAndRestoresDisplayName(String input, String first, String last, String display) {
        CustomerName name = CustomerName.parse(input);
        assertThat(name).isEqualTo(new CustomerName(first, last));
        assertThat(name.fullName()).isEqualTo(display);
    }

    @Test
    void treatsTabsAndNewlinesAsWordSeparators() {
        assertThat(CustomerName.parse("Анна\t  Мария\nИванова"))
                .isEqualTo(new CustomerName("Анна", "Мария Иванова"));
    }

    @Test
    void rejectsBlankName() {
        assertThatThrownBy(() -> CustomerName.parse("  \t "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("customerFullName is required");
    }
}
