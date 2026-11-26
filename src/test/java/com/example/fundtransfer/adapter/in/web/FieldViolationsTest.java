package com.example.fundtransfer.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.validation.FieldError;

/**
 * A14: each request field is named at most once in {@code invalidParams}, whatever the validator's order.
 *
 * <p>The messages deliberately sort opposite to their constraint codes ("length..." before "must...", but
 * "Pattern" before "Size"): validator messages depend on the locale, codes do not, so the surviving violation must
 * be chosen by code. With the real English messages both orders agree, and a test using them could not tell a
 * sort by message from a sort by code.
 */
class FieldViolationsTest {

    private static final FieldError AMOUNT_PATTERN = violation("amount", "Pattern", "must match the pattern");
    private static final FieldError AMOUNT_SIZE = violation("amount", "Size", "length out of range");

    @Test
    void keeps_the_pattern_violation_when_pattern_comes_first() {
        assertThat(FieldViolations.onePerField(List.of(AMOUNT_PATTERN, AMOUNT_SIZE)))
                .containsExactly(AMOUNT_PATTERN);
    }

    @Test
    void keeps_the_same_violation_when_size_comes_first() {
        // triangulation on order: the validator reports a field's violations in no fixed order
        assertThat(FieldViolations.onePerField(List.of(AMOUNT_SIZE, AMOUNT_PATTERN)))
                .containsExactly(AMOUNT_PATTERN);
    }

    @Test
    void entries_are_sorted_by_field_name() {
        FieldError sourceAccountId = violation("sourceAccountId", "Pattern", "must match the pattern");

        assertThat(FieldViolations.onePerField(List.of(sourceAccountId, AMOUNT_PATTERN)))
                .containsExactly(AMOUNT_PATTERN, sourceAccountId);
    }

    private static FieldError violation(String field, String code, String message) {
        return new FieldError("transferRequest", field, "rejected", false, new String[] {code}, null, message);
    }
}
