package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.order.PricingCalculator.LineItem;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PricingCalculatorTest {

    private final PricingCalculator calculator = new PricingCalculator();

    @ParameterizedTest
    @CsvSource({
        "regular,   ,              100.00",
        "vip,       ,               90.00",
        "wholesale, ,               85.00",
        "regular,   SAVE10,         90.00",
        "regular,   SAVE20PERCENT,  80.00",
        "vip,       SAVE10,         80.00",
        "wholesale, SAVE20PERCENT,  68.00",
        "unknown,   INVALID,       100.00",
        "VIP,       save10,        100.00",
        ",          ,              100.00"
    })
    void appliesCustomerDiscountBeforeCoupon(String type, String coupon, BigDecimal expected) {
        BigDecimal total = calculator.calculateOrderTotal(List.of(item("100.00", 1)), type, coupon);

        assertThat(total).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"9, 90.00", "10, 100.00", "11, 104.50"})
    void discountsOnlyLinesWithMoreThanTenUnits(int quantity, BigDecimal expected) {
        BigDecimal total = calculator.calculateOrderTotal(List.of(item("10", quantity)), "regular", null);

        assertThat(total).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "999.99,       ,  999.99",
        "1000.00,      , 1000.00",
        "1000.01,      ,  980.01",
        "1010.00, SAVE10, 1000.00",
        "1010.01, SAVE10,  980.01"
    })
    void checksLargeOrderThresholdAfterCoupon(BigDecimal price, String coupon, BigDecimal expected) {
        BigDecimal total = calculator.calculateOrderTotal(List.of(new LineItem(price, 1)), "regular", coupon);

        assertThat(total).isEqualTo(expected);
    }

    @Test
    void combinesLineCustomerCouponAndLargeOrderDiscounts() {
        List<LineItem> items = List.of(item("100", 11), item("100", 2));

        // 1045 + 200 = 1245, затем VIP, SAVE10 и скидка за сумму заказа.
        assertThat(calculator.calculateOrderTotal(items, "vip", "SAVE10"))
                .isEqualTo(new BigDecimal("1088.29"));
    }

    @Test
    void roundsHalfUpOnlyAtTheEnd() {
        assertThat(calculator.calculateOrderTotal(List.of(item("10.05", 1)), "vip", null))
                .isEqualTo(new BigDecimal("9.05"));
        assertThat(calculator.calculateOrderTotal(List.of(item("10.04", 1)), "wholesale", "SAVE20PERCENT"))
                .isEqualTo(new BigDecimal("6.83"));
    }

    @Test
    void emptyOrderHasZeroTotal() {
        assertThat(calculator.calculateOrderTotal(List.of(), "regular", null))
                .isEqualTo(new BigDecimal("0.00"));
    }

    @ParameterizedTest
    @CsvSource({"5, 1, SAVE10", "10, 1, SAVE10", "-5, 1,", "5, -1,", "5, 0,"})
    void totalCannotBeNegative(String price, int quantity, String coupon) {
        BigDecimal total = calculator.calculateOrderTotal(List.of(item(price, quantity)), "regular", coupon);

        assertThat(total).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void negativeLineReducesSubtotalBeforeZeroFloor() {
        List<LineItem> items = List.of(item("12.50", 2), item("5", -1));

        assertThat(calculator.calculateOrderTotal(items, "regular", null))
                .isEqualTo(new BigDecimal("20.00"));
    }

    private LineItem item(String price, int quantity) {
        return new LineItem(new BigDecimal(price), quantity);
    }
}
