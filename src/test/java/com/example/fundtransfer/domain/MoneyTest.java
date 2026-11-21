package com.example.fundtransfer.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Money invariants: violations are programming errors (IllegalArgumentException), not business rejections. */
class MoneyTest {

    private static Money inr(String amount) {
        return new Money(new BigDecimal(amount), Currency.INR);
    }

    private static Money usd(String amount) {
        return new Money(new BigDecimal(amount), Currency.USD);
    }

    @Test
    void plus_with_different_currency_throws_illegal_argument() {
        assertThatThrownBy(() -> inr("10.00").plus(usd("1.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void minus_with_different_currency_throws_illegal_argument() {
        assertThatThrownBy(() -> inr("10.00").minus(usd("1.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void is_at_least_an_equal_amount() {
        assertThat(inr("2000.00").isAtLeast(inr("2000.00"))).isTrue();
    }

    @Test
    void is_not_at_least_a_larger_amount() {
        assertThat(inr("2000.00").isAtLeast(inr("2000.01"))).isFalse();
    }

    @Test
    void is_at_least_with_different_currency_throws_illegal_argument() {
        assertThatThrownBy(() -> inr("10.00").isAtLeast(usd("1.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"10.5", "10.005"})
    void scale_other_than_2_throws_illegal_argument(String amount) {
        assertThatThrownBy(() -> inr(amount)).isInstanceOf(IllegalArgumentException.class);
    }
}
