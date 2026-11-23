package com.example.fundtransfer.acceptance;

import static com.example.fundtransfer.acceptance.support.TransferRequestBody.aTransfer;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.fundtransfer.acceptance.support.AcceptanceTestBase;
import com.example.fundtransfer.acceptance.support.ApiResponse;
import com.example.fundtransfer.acceptance.support.TransferRequestBody;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Acceptance tests for doc/spec/transfer-funds.md against src/main/resources/openapi/fund-transfer-api.yaml.
 */
@DisplayName("Transfer funds")
class TransferFundsAcceptanceIT extends AcceptanceTestBase {

    /** Spec reference data: balances before any transfer. */
    private static final Map<String, String> REFERENCE_BALANCES = Map.of(
            "ACC-1001", "100000.00 INR",
            "ACC-1002", "5000.00 INR",
            "ACC-2001", "2000.00 INR",
            "ACC-3001", "1000.00 INR",
            "ACC-4001", "1000.00 USD");

    /** Spec reference data: current date/time 2026-11-15 10:00 Asia/Kolkata, rendered per A13. */
    private static final String SPEC_NOW = "2026-11-15T10:00:00+05:30";

    /** Spec "Rejection reasons", R6. */
    private static final String DAILY_LIMIT_EXCEEDED_REASON =
            "the daily transfer limit of the source account would be exceeded";

    /** Spec "Rejection reasons", R8. */
    private static final String REQUEST_ID_ALREADY_USED_REASON =
            "the request identifier has already been used for a different transfer";

    @BeforeEach
    void givenReferenceData() {
        accounts.givenReferenceAccounts();
    }

    // ---------- R1: amount greater than zero, at most 2 decimal places ----------

    @Test
    @DisplayName("R1-E1: a transfer of 100.00 INR is accepted")
    void r1_e1_transfer_of_100_is_accepted() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0001")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("100.00")
                .currency("INR"));

        assertAccepted(response, "REQ-0001", "ACC-1001", "ACC-1002", "100.00", "INR");
        assertBalances(Map.of("ACC-1001", "99900.00 INR", "ACC-1002", "5100.00 INR"));
    }

    @Test
    @DisplayName("R1-E2: 0.01 INR, the smallest valid amount, is accepted")
    void r1_e2_smallest_valid_amount_is_accepted() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0002")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("0.01")
                .currency("INR"));

        assertAccepted(response, "REQ-0002", "ACC-1001", "ACC-1002", "0.01", "INR");
        assertBalances(Map.of("ACC-1001", "99999.99 INR", "ACC-1002", "5000.01 INR"));
    }

    @Test
    @DisplayName("R1-E3: 0.00 INR is rejected: the amount must be greater than zero")
    void r1_e3_zero_amount_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0003")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("0.00")
                .currency("INR"));

        assertRejected(response, 422, "AMOUNT_NOT_POSITIVE", "amount-not-positive",
                "the amount must be greater than zero");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R1-E4: -50.00 INR is rejected: the amount must be greater than zero")
    void r1_e4_negative_amount_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0004")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("-50.00")
                .currency("INR"));

        assertRejected(response, 422, "AMOUNT_NOT_POSITIVE", "amount-not-positive",
                "the amount must be greater than zero");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R1-E5: 10.005 INR is rejected: the amount has more than 2 decimal places")
    void r1_e5_more_than_2_decimals_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0005")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("10.005")
                .currency("INR"));

        assertRejected(response, 422, "AMOUNT_TOO_MANY_DECIMALS", "amount-too-many-decimals",
                "the amount has more than 2 decimal places");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R1-E6: 10.000 INR is accepted as 10.00 INR")
    void r1_e6_trailing_zero_decimals_are_accepted_as_2_decimals() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0006")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("10.000")
                .currency("INR"));

        assertAccepted(response, "REQ-0006", "ACC-1001", "ACC-1002", "10.00", "INR");
        assertBalances(Map.of("ACC-1001", "99990.00 INR", "ACC-1002", "5010.00 INR"));
    }

    // ---------- R2: source and destination exist and are active ----------

    @Test
    @DisplayName("R2-E1: a transfer to another customer's account is accepted")
    void r2_e1_transfer_to_another_customers_account_is_accepted() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0011")
                .from("ACC-1001")
                .to("ACC-2001")
                .amount("500.00")
                .currency("INR"));

        assertAccepted(response, "REQ-0011", "ACC-1001", "ACC-2001", "500.00", "INR");
        assertBalances(Map.of("ACC-1001", "99500.00 INR", "ACC-2001", "2500.00 INR"));
    }

    @Test
    @DisplayName("R2-E2: an unknown source account is rejected: the source account does not exist")
    void r2_e2_unknown_source_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0012")
                .from("ACC-9999")
                .to("ACC-1002")
                .amount("100.00")
                .currency("INR"));

        assertRejected(response, 422, "SOURCE_ACCOUNT_NOT_FOUND", "source-account-not-found",
                "the source account does not exist");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R2-E3: an unknown destination account is rejected: the destination account cannot receive transfers")
    void r2_e3_unknown_destination_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0013")
                .from("ACC-1001")
                .to("ACC-9999")
                .amount("100.00")
                .currency("INR"));

        assertRejected(response, 422, "DESTINATION_ACCOUNT_CANNOT_RECEIVE", "destination-account-cannot-receive",
                "the destination account cannot receive transfers");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R2-E4: a frozen source account is rejected: the source account is frozen")
    void r2_e4_frozen_source_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0014")
                .from("ACC-3001")
                .to("ACC-1002")
                .amount("100.00")
                .currency("INR"));

        assertRejected(response, 422, "SOURCE_ACCOUNT_FROZEN", "source-account-frozen",
                "the source account is frozen");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R2-E5: a frozen destination account is rejected: the destination account cannot receive transfers")
    void r2_e5_frozen_destination_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0015")
                .from("ACC-1001")
                .to("ACC-3001")
                .amount("100.00")
                .currency("INR"));

        assertRejected(response, 422, "DESTINATION_ACCOUNT_CANNOT_RECEIVE", "destination-account-cannot-receive",
                "the destination account cannot receive transfers");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R2-E6: an unknown source is reported before a frozen destination: the source account does not exist")
    void r2_e6_unknown_source_is_checked_before_frozen_destination() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0016")
                .from("ACC-9999")
                .to("ACC-3001")
                .amount("100.00")
                .currency("INR"));

        assertRejected(response, 422, "SOURCE_ACCOUNT_NOT_FOUND", "source-account-not-found",
                "the source account does not exist");
        assertBalances(Map.of());
    }

    // ---------- R3: source and destination must be different accounts ----------

    @Test
    @DisplayName("R3-E1: a transfer between two different accounts of the same owner is accepted")
    void r3_e1_different_accounts_of_same_owner_is_accepted() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0021")
                .from("ACC-1002")
                .to("ACC-1001")
                .amount("200.00")
                .currency("INR"));

        assertAccepted(response, "REQ-0021", "ACC-1002", "ACC-1001", "200.00", "INR");
        assertBalances(Map.of("ACC-1002", "4800.00 INR", "ACC-1001", "100200.00 INR"));
    }

    @Test
    @DisplayName("R3-E2: the same source and destination account is rejected: "
            + "the source and destination must be different accounts")
    void r3_e2_same_source_and_destination_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0022")
                .from("ACC-1001")
                .to("ACC-1001")
                .amount("100.00")
                .currency("INR"));

        assertRejected(response, 422, "SAME_ACCOUNT", "same-account",
                "the source and destination must be different accounts");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R3-E3: a frozen account sending to itself is rejected: the source account is frozen (R2 before R3)")
    void r3_e3_frozen_source_is_checked_before_same_account() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0023")
                .from("ACC-3001")
                .to("ACC-3001")
                .amount("100.00")
                .currency("INR"));

        assertRejected(response, 422, "SOURCE_ACCOUNT_FROZEN", "source-account-frozen",
                "the source account is frozen");
        assertBalances(Map.of());
    }

    // ---------- R4: transfer currency equals both accounts' currency ----------

    @Test
    @DisplayName("R4-E1: a transfer in INR between two INR accounts is accepted")
    void r4_e1_matching_currencies_is_accepted() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0031")
                .from("ACC-1001")
                .to("ACC-2001")
                .amount("300.00")
                .currency("INR"));

        assertAccepted(response, "REQ-0031", "ACC-1001", "ACC-2001", "300.00", "INR");
        assertBalances(Map.of("ACC-1001", "99700.00 INR", "ACC-2001", "2300.00 INR"));
    }

    @Test
    @DisplayName("R4-E2: USD from an INR source to an INR destination is rejected: "
            + "the currency does not match the source account (both mismatch; source before destination)")
    void r4_e2_currency_not_matching_source_is_reported_before_destination_mismatch() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0032")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("100.00")
                .currency("USD"));

        assertRejected(response, 422, "SOURCE_CURRENCY_MISMATCH", "source-currency-mismatch",
                "the currency does not match the source account");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R4-E3: INR to a USD destination is rejected: the destination account cannot receive transfers")
    void r4_e3_currency_not_matching_destination_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0033")
                .from("ACC-1001")
                .to("ACC-4001")
                .amount("100.00")
                .currency("INR"));

        assertRejected(response, 422, "DESTINATION_ACCOUNT_CANNOT_RECEIVE", "destination-account-cannot-receive",
                "the destination account cannot receive transfers");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R4-E4: USD from a USD source to an INR destination is rejected: "
            + "the destination account cannot receive transfers")
    void r4_e4_source_matches_but_destination_does_not_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0034")
                .from("ACC-4001")
                .to("ACC-1001")
                .amount("100.00")
                .currency("USD"));

        assertRejected(response, 422, "DESTINATION_ACCOUNT_CANNOT_RECEIVE", "destination-account-cannot-receive",
                "the destination account cannot receive transfers");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R4-E5: USD from an INR source to a USD destination is rejected: "
            + "the currency does not match the source account although the destination matches")
    void r4_e5_currency_not_matching_source_is_rejected_although_destination_matches() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0035")
                .from("ACC-1001")
                .to("ACC-4001")
                .amount("100.00")
                .currency("USD"));

        assertRejected(response, 422, "SOURCE_CURRENCY_MISMATCH", "source-currency-mismatch",
                "the currency does not match the source account");
        assertBalances(Map.of());
    }

    // ---------- R5: source balance must cover the amount (no overdraft) ----------

    @Test
    @DisplayName("R5-E1: 1,500.00 INR from ACC-2001 (balance 2,000.00) is accepted")
    void r5_e1_transfer_within_balance_is_accepted() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0041")
                .from("ACC-2001")
                .to("ACC-1001")
                .amount("1500.00")
                .currency("INR"));

        assertAccepted(response, "REQ-0041", "ACC-2001", "ACC-1001", "1500.00", "INR");
        assertBalances(Map.of("ACC-2001", "500.00 INR", "ACC-1001", "101500.00 INR"));
    }

    @Test
    @DisplayName("R5-E2: exactly the full balance of 2,000.00 INR is accepted")
    void r5_e2_transfer_of_exactly_the_full_balance_is_accepted() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0042")
                .from("ACC-2001")
                .to("ACC-1001")
                .amount("2000.00")
                .currency("INR"));

        assertAccepted(response, "REQ-0042", "ACC-2001", "ACC-1001", "2000.00", "INR");
        assertBalances(Map.of("ACC-2001", "0.00 INR", "ACC-1001", "102000.00 INR"));
    }

    @Test
    @DisplayName("R5-E3: 2,000.01 INR from ACC-2001 is rejected: insufficient funds in the source account")
    void r5_e3_transfer_above_balance_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0043")
                .from("ACC-2001")
                .to("ACC-1001")
                .amount("2000.01")
                .currency("INR"));

        assertRejected(response, 422, "INSUFFICIENT_FUNDS", "insufficient-funds",
                "insufficient funds in the source account");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R5-E4: 10,000.01 INR is rejected: insufficient funds in the source account (R5 before R6)")
    void r5_e4_insufficient_funds_is_reported_before_daily_limit() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0044")
                .from("ACC-2001")
                .to("ACC-1001")
                .amount("10000.01")
                .currency("INR"));

        assertRejected(response, 422, "INSUFFICIENT_FUNDS", "insufficient-funds",
                "insufficient funds in the source account");
        assertBalances(Map.of());
    }

    // ---------- R6: day total of accepted transfers from a source within its daily limit ----------

    @Test
    @DisplayName("R6-E1: 5,000.00 INR after 20,000.00 INR today is accepted (day total exactly 25,000.00)")
    void r6_e1_day_total_exactly_at_limit_is_accepted() {
        ApiResponse given = transferAt(LocalDateTime.of(2026, 11, 15, 9, 0), aTransfer()
                .requestId("REQ-0050")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("20000.00")
                .currency("INR"));
        assertThat(given.status()).as("Given: 20,000.00 INR accepted at 09:00, body: %s", given.body())
                .isEqualTo(201);
        assertBalances(Map.of("ACC-1001", "80000.00 INR", "ACC-1002", "25000.00 INR"));
        clock.setTo(LocalDateTime.of(2026, 11, 15, 10, 0));

        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0051")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("5000.00")
                .currency("INR"));

        assertAccepted(response, "REQ-0051", "ACC-1001", "ACC-1002", "5000.00", "INR");
        assertBalances(Map.of("ACC-1001", "75000.00 INR", "ACC-1002", "30000.00 INR"));
    }

    @Test
    @DisplayName("R6-E2: 5,000.01 INR after 20,000.00 INR today is rejected: "
            + "the daily transfer limit of the source account would be exceeded")
    void r6_e2_day_total_above_limit_is_rejected() {
        ApiResponse given = transferAt(LocalDateTime.of(2026, 11, 15, 9, 0), aTransfer()
                .requestId("REQ-0050")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("20000.00")
                .currency("INR"));
        assertThat(given.status()).as("Given: 20,000.00 INR accepted at 09:00, body: %s", given.body())
                .isEqualTo(201);
        assertBalances(Map.of("ACC-1001", "80000.00 INR", "ACC-1002", "25000.00 INR"));
        clock.setTo(LocalDateTime.of(2026, 11, 15, 10, 0));

        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0052")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("5000.01")
                .currency("INR"));

        assertRejected(response, 422, "DAILY_LIMIT_EXCEEDED", "daily-limit-exceeded", DAILY_LIMIT_EXCEEDED_REASON);
        assertBalances(Map.of("ACC-1001", "80000.00 INR", "ACC-1002", "25000.00 INR"));
    }

    @Test
    @DisplayName("R6-E3: 25,000.01 INR with no transfers today is rejected: "
            + "the daily transfer limit of the source account would be exceeded")
    void r6_e3_single_transfer_above_limit_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0053")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("25000.01")
                .currency("INR"));

        assertRejected(response, 422, "DAILY_LIMIT_EXCEEDED", "daily-limit-exceeded", DAILY_LIMIT_EXCEEDED_REASON);
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R6-E4: 25,000.00 INR at 00:00 after 25,000.00 INR at 23:59 the day before is accepted (new day)")
    void r6_e4_transfer_after_midnight_starts_a_new_day() {
        ApiResponse given = transferAt(LocalDateTime.of(2026, 11, 14, 23, 59), aTransfer()
                .requestId("REQ-0050")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("25000.00")
                .currency("INR"));
        assertThat(given.status()).as("Given: 25,000.00 INR accepted on 2026-11-14 at 23:59, body: %s",
                given.body()).isEqualTo(201);
        assertBalances(Map.of("ACC-1001", "75000.00 INR", "ACC-1002", "30000.00 INR"));
        clock.setTo(LocalDateTime.of(2026, 11, 15, 0, 0));

        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0054")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("25000.00")
                .currency("INR"));

        assertAccepted(response, "REQ-0054", "ACC-1001", "ACC-1002", "25000.00", "INR",
                "2026-11-15T00:00:00+05:30");
        assertBalances(Map.of("ACC-1001", "50000.00 INR", "ACC-1002", "55000.00 INR"));
    }

    @Test
    @DisplayName("R6-E5: 25,000.00 INR after a rejected 30,000.00 INR today is accepted "
            + "(rejected transfers do not count)")
    void r6_e5_rejected_transfers_do_not_count_toward_the_limit() {
        ApiResponse given = transferAt(LocalDateTime.of(2026, 11, 15, 9, 0), aTransfer()
                .requestId("REQ-0050")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("30000.00")
                .currency("INR"));
        assertRejected(given, 422, "DAILY_LIMIT_EXCEEDED", "daily-limit-exceeded", DAILY_LIMIT_EXCEEDED_REASON);
        assertBalances(Map.of());
        clock.setTo(LocalDateTime.of(2026, 11, 15, 10, 0));

        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0055")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("25000.00")
                .currency("INR"));

        assertAccepted(response, "REQ-0055", "ACC-1001", "ACC-1002", "25000.00", "INR");
        assertBalances(Map.of("ACC-1001", "75000.00 INR", "ACC-1002", "30000.00 INR"));
    }

    @Test
    @DisplayName("R6-E6: 25,000.00 INR from ACC-1001 after it received 5,000.00 INR today is accepted "
            + "(money received does not count)")
    void r6_e6_money_received_does_not_count_toward_the_limit() {
        ApiResponse given = transferAt(LocalDateTime.of(2026, 11, 15, 9, 0), aTransfer()
                .requestId("REQ-0050")
                .from("ACC-1002")
                .to("ACC-1001")
                .amount("5000.00")
                .currency("INR"));
        assertThat(given.status()).as("Given: 5,000.00 INR from ACC-1002 to ACC-1001 accepted at 09:00, body: %s",
                given.body()).isEqualTo(201);
        assertBalances(Map.of("ACC-1002", "0.00 INR", "ACC-1001", "105000.00 INR"));
        clock.setTo(LocalDateTime.of(2026, 11, 15, 10, 0));

        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0056")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("25000.00")
                .currency("INR"));

        assertAccepted(response, "REQ-0056", "ACC-1001", "ACC-1002", "25000.00", "INR");
        assertBalances(Map.of("ACC-1001", "80000.00 INR", "ACC-1002", "25000.00 INR"));
    }

    // ---------- R7: debit and credit by exactly the amount ----------

    @Test
    @DisplayName("R7-E1: an accepted transfer debits the source, credits the destination and returns the full outcome")
    void r7_e1_accepted_transfer_returns_full_outcome() {
        // Given: reference data; current time 2026-11-15 10:00 Asia/Kolkata (clock default)

        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0061")
                .from("ACC-1001")
                .to("ACC-2001")
                .amount("1234.56")
                .currency("INR"));

        assertAccepted(response, "REQ-0061", "ACC-1001", "ACC-2001", "1234.56", "INR");
        assertBalances(Map.of("ACC-1001", "98765.44 INR", "ACC-2001", "3234.56 INR"));
    }

    // ---------- R8: a request identifier is executed at most once ----------

    @Test
    @DisplayName("R8-E1: resubmitting accepted REQ-0071 with the same details returns the original outcome "
            + "and moves no money")
    void r8_e1_resubmission_with_same_details_returns_original_outcome() {
        ApiResponse original = givenAcceptedReq0071At1000();
        clock.setTo(LocalDateTime.of(2026, 11, 15, 10, 5));

        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0071")
                .from("ACC-1001")
                .to("ACC-2001")
                .amount("1000.00")
                .currency("INR"));

        assertResubmitted(response, original, "REQ-0071", "ACC-1001", "ACC-2001", "1000.00", "INR");
        assertBalances(Map.of("ACC-1001", "99000.00 INR", "ACC-2001", "3000.00 INR"));
    }

    @Test
    @DisplayName("R8-E2: a transfer without a request identifier is rejected: a request identifier is required")
    void r8_e2_missing_request_id_is_rejected() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0072")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("100.00")
                .currency("INR")
                .without("requestId"));

        assertRejected(response, 400, "REQUEST_ID_REQUIRED", "request-id-required",
                "a request identifier is required");
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("R8-E3: REQ-0071 reused with a different amount is rejected: "
            + "the request identifier has already been used for a different transfer")
    void r8_e3_reused_request_id_with_different_amount_is_rejected() {
        givenAcceptedReq0071At1000();
        clock.setTo(LocalDateTime.of(2026, 11, 15, 10, 5));

        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0071")
                .from("ACC-1001")
                .to("ACC-2001")
                .amount("2000.00")
                .currency("INR"));

        assertRejected(response, 422, "REQUEST_ID_ALREADY_USED", "request-id-already-used",
                REQUEST_ID_ALREADY_USED_REASON);
        assertBalances(Map.of("ACC-1001", "99000.00 INR", "ACC-2001", "3000.00 INR"));
    }

    @Test
    @DisplayName("R8-E4: REQ-0071 reused for a different source and destination is rejected: "
            + "the request identifier has already been used for a different transfer")
    void r8_e4_reused_request_id_with_different_accounts_is_rejected() {
        givenAcceptedReq0071At1000();
        clock.setTo(LocalDateTime.of(2026, 11, 15, 10, 5));

        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0071")
                .from("ACC-2001")
                .to("ACC-1002")
                .amount("1000.00")
                .currency("INR"));

        assertRejected(response, 422, "REQUEST_ID_ALREADY_USED", "request-id-already-used",
                REQUEST_ID_ALREADY_USED_REASON);
        assertBalances(Map.of("ACC-1001", "99000.00 INR", "ACC-2001", "3000.00 INR"));
    }

    @Test
    @DisplayName("R8-E5: resubmitting accepted REQ-0075 returns the original outcome, "
            + "not insufficient funds (R8 checked first)")
    void r8_e5_resubmission_returns_original_outcome_before_insufficient_funds() {
        ApiResponse original = transferAt(LocalDateTime.of(2026, 11, 15, 10, 0), aTransfer()
                .requestId("REQ-0075")
                .from("ACC-2001")
                .to("ACC-1001")
                .amount("2000.00")
                .currency("INR"));
        assertAccepted(original, "REQ-0075", "ACC-2001", "ACC-1001", "2000.00", "INR");
        assertBalances(Map.of("ACC-2001", "0.00 INR", "ACC-1001", "102000.00 INR"));
        clock.setTo(LocalDateTime.of(2026, 11, 15, 10, 5));

        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0075")
                .from("ACC-2001")
                .to("ACC-1001")
                .amount("2000.00")
                .currency("INR"));

        assertResubmitted(response, original, "REQ-0075", "ACC-2001", "ACC-1001", "2000.00", "INR");
        assertBalances(Map.of("ACC-2001", "0.00 INR", "ACC-1001", "102000.00 INR"));
    }

    @Test
    @DisplayName("R8-E6: resubmitting rejected REQ-0076 is evaluated as a new request and accepted")
    void r8_e6_rejected_request_is_evaluated_again_as_new() {
        ApiResponse rejected = transferAt(LocalDateTime.of(2026, 11, 15, 9, 0), aTransfer()
                .requestId("REQ-0076")
                .from("ACC-2001")
                .to("ACC-1001")
                .amount("2000.01")
                .currency("INR"));
        assertRejected(rejected, 422, "INSUFFICIENT_FUNDS", "insufficient-funds",
                "insufficient funds in the source account");
        assertBalances(Map.of());
        ApiResponse accepted = transferAt(LocalDateTime.of(2026, 11, 15, 9, 30), aTransfer()
                .requestId("REQ-0077")
                .from("ACC-1001")
                .to("ACC-2001")
                .amount("500.00")
                .currency("INR"));
        assertAccepted(accepted, "REQ-0077", "ACC-1001", "ACC-2001", "500.00", "INR",
                "2026-11-15T09:30:00+05:30");
        assertBalances(Map.of("ACC-2001", "2500.00 INR", "ACC-1001", "99500.00 INR"));
        clock.setTo(LocalDateTime.of(2026, 11, 15, 10, 0));

        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0076")
                .from("ACC-2001")
                .to("ACC-1001")
                .amount("2000.01")
                .currency("INR"));

        assertAccepted(response, "REQ-0076", "ACC-2001", "ACC-1001", "2000.01", "INR");
        assertBalances(Map.of("ACC-2001", "499.99 INR", "ACC-1001", "101500.01 INR"));
    }

    // ---------- given steps ----------

    /** R8-E1 Given: at 10:00, REQ-0071 accepted, 1,000.00 INR from ACC-1001 to ACC-2001. Returns its outcome. */
    private ApiResponse givenAcceptedReq0071At1000() {
        ApiResponse original = transferAt(LocalDateTime.of(2026, 11, 15, 10, 0), aTransfer()
                .requestId("REQ-0071")
                .from("ACC-1001")
                .to("ACC-2001")
                .amount("1000.00")
                .currency("INR"));
        assertAccepted(original, "REQ-0071", "ACC-1001", "ACC-2001", "1000.00", "INR");
        assertBalances(Map.of("ACC-1001", "99000.00 INR", "ACC-2001", "3000.00 INR"));
        return original;
    }

    /** A "Given" transfer made through the API with the clock set to that moment (Asia/Kolkata). */
    private ApiResponse transferAt(LocalDateTime kolkataTime, TransferRequestBody request) {
        clock.setTo(kolkataTime);
        return transferApi.submit(request);
    }

    // ---------- assertions (documents are the source of every expected value) ----------

    /** A10, A11, A12, A13, A18: a new accepted transfer executed at the spec's current date/time. */
    private static void assertAccepted(ApiResponse response, String requestId, String source, String destination,
            String amount, String currency) {
        assertAccepted(response, requestId, source, destination, amount, currency, SPEC_NOW);
    }

    /** A10, A11, A12, A13, A18: a new accepted transfer and its full outcome. */
    private static void assertAccepted(ApiResponse response, String requestId, String source, String destination,
            String amount, String currency, String executedAt) {
        assertThat(response.status()).as("A10: new transfer, body: %s", response.body()).isEqualTo(201);
        assertThat(MediaType.parseMediaType(response.contentType()).isCompatibleWith(MediaType.APPLICATION_JSON))
                .as("A18: content type %s", response.contentType()).isTrue();

        assertThat(response.jsonKeys()).as("A11 / D13: outcome fields only, never a balance")
                .containsExactlyInAnyOrder("transferId", "requestId", "sourceAccountId", "destinationAccountId",
                        "amount", "currency", "status", "executedAt");
        String transferId = (String) response.json("$.transferId");
        assertThat(UUID.fromString(transferId).toString()).as("A12: transferId is a UUID")
                .isEqualToIgnoringCase(transferId);
        assertThat(response.json("$.requestId")).isEqualTo(requestId);
        assertThat(response.json("$.sourceAccountId")).isEqualTo(source);
        assertThat(response.json("$.destinationAccountId")).isEqualTo(destination);
        assertThat(response.json("$.amount")).as("A11: always 2 decimals").isEqualTo(amount);
        assertThat(response.json("$.currency")).isEqualTo(currency);
        assertThat(response.json("$.status")).isEqualTo("ACCEPTED");
        assertThat(response.json("$.executedAt")).as("A13").isEqualTo(executedAt);
    }

    /** A10, A11, R8: a resubmission returns 200 and the original outcome, the same transferId and executedAt. */
    private static void assertResubmitted(ApiResponse response, ApiResponse original, String requestId,
            String source, String destination, String amount, String currency) {
        assertThat(response.status()).as("A10: resubmission, body: %s", response.body()).isEqualTo(200);
        assertThat(MediaType.parseMediaType(response.contentType()).isCompatibleWith(MediaType.APPLICATION_JSON))
                .as("A18: content type %s", response.contentType()).isTrue();

        assertThat(response.jsonKeys()).as("A11 / D13: outcome fields only, never a balance")
                .containsExactlyInAnyOrder("transferId", "requestId", "sourceAccountId", "destinationAccountId",
                        "amount", "currency", "status", "executedAt");
        assertThat(response.json("$.transferId")).as("R8: the original transfer identifier")
                .isEqualTo(original.json("$.transferId"));
        assertThat(response.json("$.executedAt")).as("R8: the original execution time")
                .isEqualTo(original.json("$.executedAt"))
                .isEqualTo(SPEC_NOW);
        assertThat(response.json("$.requestId")).isEqualTo(requestId);
        assertThat(response.json("$.sourceAccountId")).isEqualTo(source);
        assertThat(response.json("$.destinationAccountId")).isEqualTo(destination);
        assertThat(response.json("$.amount")).as("A11: always 2 decimals").isEqualTo(amount);
        assertThat(response.json("$.currency")).isEqualTo(currency);
        assertThat(response.json("$.status")).isEqualTo("ACCEPTED");
    }

    /** A15, A16, A18: an RFC 9457 business rejection with the exact spec reason. */
    private static void assertRejected(ApiResponse response, int status, String code, String typeSlug,
            String detail) {
        assertThat(response.status()).as("A15: body: %s", response.body()).isEqualTo(status);
        assertThat(MediaType.parseMediaType(response.contentType())
                .isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .as("A18: content type %s", response.contentType()).isTrue();

        assertThat(response.jsonKeys()).as("A16: problem fields only, no invalidParams (A14)")
                .containsExactlyInAnyOrder("type", "title", "status", "detail", "instance", "code");
        assertThat(response.json("$.type")).as("A16").isEqualTo("https://example.com/problems/" + typeSlug);
        assertThat((String) response.json("$.title")).as("A16: title present").isNotBlank();
        assertThat(response.json("$.status")).as("A16: body status equals HTTP status").isEqualTo(status);
        assertThat(response.json("$.detail")).as("spec rejection reason").isEqualTo(detail);
        assertThat(response.json("$.instance")).as("A16").isEqualTo("/transfers");
        assertThat(response.json("$.code")).isEqualTo(code);
    }

    /** Balances of all reference accounts: the given changes, every other account unchanged. */
    private void assertBalances(Map<String, String> changed) {
        Map<String, String> expected = new LinkedHashMap<>(REFERENCE_BALANCES);
        expected.putAll(changed);
        expected.forEach((account, balance) -> assertThat(accounts.balanceOf(account))
                .as(changed.containsKey(account) ? "balance of %s" : "%s unchanged", account)
                .isEqualTo(balance));
    }
}
