package com.example.fundtransfer.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TransferAmountTest {

    private static TransferAmount inrTransferAmount(String amount) {
        return TransferAmount.of(new BigDecimal(amount), Currency.INR);
    }

    @ParameterizedTest(name = "{0} INR")
    @ValueSource(strings = {"0.00", "-50.00"}) // R1-E3, R1-E4
    void r1_e3_e4_amount_not_greater_than_zero_is_rejected(String amount) {
        assertThatThrownBy(() -> inrTransferAmount(amount))
                .isInstanceOf(AmountNotPositiveException.class)
                .extracting(e -> ((TransferRejectedException) e).reason())
                .isEqualTo(RejectionReason.AMOUNT_NOT_POSITIVE);
    }

    @Test
    void r1_e5_more_than_2_decimals_is_rejected() {
        assertThatThrownBy(() -> inrTransferAmount("10.005"))
                .isInstanceOf(AmountTooManyDecimalsException.class)
                .extracting(e -> ((TransferRejectedException) e).reason())
                .isEqualTo(RejectionReason.AMOUNT_TOO_MANY_DECIMALS);
    }

    @Test
    void r1_e6_trailing_zeros_are_normalised_to_2_decimals() {
        assertThat(inrTransferAmount("10.000").value()).isEqualTo(new Money(new BigDecimal("10.00"), Currency.INR));
    }
}
