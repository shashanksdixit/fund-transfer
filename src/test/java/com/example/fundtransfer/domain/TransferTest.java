package com.example.fundtransfer.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferTest {

    private static final AccountId ACC_1001 = new AccountId("ACC-1001");
    private static final AccountId ACC_2001 = new AccountId("ACC-2001");

    /** R8-E1 Given: REQ-0071, 1,000.00 INR from ACC-1001 to ACC-2001. */
    private static final Transfer REQ_0071 = new Transfer(new TransferId(UUID.randomUUID()), new RequestId("REQ-0071"),
            ACC_1001, ACC_2001, new Money(new BigDecimal("1000.00"), Currency.INR),
            Instant.parse("2026-11-15T04:30:00Z"));

    @Test
    void r8_e1_matches_the_same_raw_details() {
        assertThat(REQ_0071.matches(ACC_1001, ACC_2001, new BigDecimal("1000.00"), Currency.INR)).isTrue();
    }

    @Test
    void d14_matches_an_amount_equal_by_value() {
        assertThat(REQ_0071.matches(ACC_1001, ACC_2001, new BigDecimal("1000.0"), Currency.INR)).isTrue();
    }

    @Test
    void r8_e3_does_not_match_a_different_amount() {
        assertThat(REQ_0071.matches(ACC_1001, ACC_2001, new BigDecimal("2000.00"), Currency.INR)).isFalse();
    }

    @Test
    void r8_e4_does_not_match_a_different_source() {
        assertThat(REQ_0071.matches(new AccountId("ACC-1002"), ACC_2001, new BigDecimal("1000.00"), Currency.INR))
                .isFalse();
    }

    @Test
    void d8_does_not_match_a_different_currency() {
        assertThat(REQ_0071.matches(ACC_1001, ACC_2001, new BigDecimal("1000.00"), Currency.USD)).isFalse();
    }

    @Test
    void d8_does_not_match_a_different_destination() {
        assertThat(REQ_0071.matches(ACC_1001, new AccountId("ACC-1002"), new BigDecimal("1000.00"), Currency.INR))
                .isFalse();
    }
}
