package com.example.fundtransfer.acceptance;

import static com.example.fundtransfer.acceptance.support.FaultInjectingTransferRepository.FAULT_MESSAGE;
import static com.example.fundtransfer.acceptance.support.FaultInjectingTransferRepository.FAULT_REQUEST_ID;
import static com.example.fundtransfer.acceptance.support.TransferRequestBody.aTransfer;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.fundtransfer.acceptance.support.AcceptanceTestBase;
import com.example.fundtransfer.acceptance.support.ApiResponse;
import com.example.fundtransfer.acceptance.support.FaultInjectingTransferRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Contract-level acceptance tests (A3, A4, A5, A9, A13, A14, A17) against src/main/resources/openapi/fund-transfer-api.yaml.
 * Every expected value comes from an A-decision or a named example of the contract; balances come from the
 * spec's reference accounts.
 */
@DisplayName("Transfer API contract")
class TransfersApiContractIT extends AcceptanceTestBase {

    /** Spec reference data: balances before any transfer. */
    private static final Map<String, String> REFERENCE_BALANCES = Map.of(
            "ACC-1001", "100000.00 INR",
            "ACC-1002", "5000.00 INR",
            "ACC-2001", "2000.00 INR",
            "ACC-3001", "1000.00 INR",
            "ACC-4001", "1000.00 USD");

    private static final List<String> PROBLEM_FIELDS =
            List.of("type", "title", "status", "detail", "instance", "code");

    @BeforeEach
    void givenReferenceData() {
        accounts.givenReferenceAccounts();
    }

    @Test
    @DisplayName("A13: executedAt is truncated to whole seconds (clock at 10:00:00.123)")
    void a13_executed_at_has_second_precision() {
        clock.setTo(LocalDateTime.of(2026, 11, 15, 10, 0, 0, 123_000_000));

        // R7-E1-Request example
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0061")
                .from("ACC-1001")
                .to("ACC-2001")
                .amount("1234.56")
                .currency("INR"));

        // A10, A11, A12, A18, R7-E1-Outcome example
        assertThat(response.status()).as("A10: new transfer, body: %s", response.body()).isEqualTo(201);
        assertThat(MediaType.parseMediaType(response.contentType()).isCompatibleWith(MediaType.APPLICATION_JSON))
                .as("A18: content type %s", response.contentType()).isTrue();
        assertThat(response.jsonKeys()).as("A11: outcome fields only")
                .containsExactlyInAnyOrder("transferId", "requestId", "sourceAccountId", "destinationAccountId",
                        "amount", "currency", "status", "executedAt");
        String transferId = (String) response.json("$.transferId");
        assertThat(UUID.fromString(transferId).toString()).as("A12: transferId is a UUID")
                .isEqualToIgnoringCase(transferId);
        assertThat(response.json("$.requestId")).isEqualTo("REQ-0061");
        assertThat(response.json("$.sourceAccountId")).isEqualTo("ACC-1001");
        assertThat(response.json("$.destinationAccountId")).isEqualTo("ACC-2001");
        assertThat(response.json("$.amount")).as("A11: always 2 decimals").isEqualTo("1234.56");
        assertThat(response.json("$.currency")).isEqualTo("INR");
        assertThat(response.json("$.status")).isEqualTo("ACCEPTED");
        assertThat(response.json("$.executedAt")).as("A13: second precision, offset +05:30")
                .isEqualTo("2026-11-15T10:00:00+05:30");
        assertBalances(Map.of("ACC-1001", "98765.44 INR", "ACC-2001", "3234.56 INR"));
    }

    @Test
    @DisplayName("A14 / CONTRACT malformed-json: a body that cannot be parsed is INVALID_REQUEST without invalidParams")
    void a14_contract_malformed_json_is_invalid_request() {
        ApiResponse response = transferApi.submitRaw("{\"requestId\":\"REQ-0902\",\"sourceAccountId\":\"ACC-1001\",");

        // malformed-json-Problem example
        assertProblem(response, 400, "invalid-request", "Invalid request", "the request is invalid",
                "INVALID_REQUEST", false);
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("A14 / CONTRACT invalid-currency: currency EUR is INVALID_REQUEST naming currency")
    void a14_contract_invalid_currency_is_invalid_request() {
        // invalid-currency-Request example
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0901")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("100.00")
                .currency("EUR"));

        // invalid-currency-Problem example
        assertProblem(response, 400, "invalid-request", "Invalid request", "the request is invalid",
                "INVALID_REQUEST", true);
        assertThat(response.json("$.invalidParams[*].name")).as("A14: exactly one entry, name only (never reason)")
                .isEqualTo(List.of("currency"));
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("A9, A14 / CONTRACT over-long-amount: a 41-digit amount is INVALID_REQUEST naming amount once")
    void a14_contract_over_long_amount_names_amount_once() {
        // over-long-amount-Problem summary: "amount of 41 digits breaks both its pattern and maxLength";
        // other fields from the invalid-currency-Request example
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0903")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("1".repeat(41))
                .currency("INR"));

        // over-long-amount-Problem example
        assertProblem(response, 400, "invalid-request", "Invalid request", "the request is invalid",
                "INVALID_REQUEST", true);
        assertThat(response.json("$.invalidParams[*].name"))
                .as("A14: amount named once, name only (never reason), body: %s", response.body())
                .isEqualTo(List.of("amount"));
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("A3, A14: a 65-character requestId is INVALID_REQUEST (not REQUEST_ID_REQUIRED) naming requestId once")
    void a3_a14_over_long_request_id_is_invalid_request_naming_request_id_once() {
        // A3: pattern ^[A-Za-z0-9-]{1,64}$, maxLength 64; 65 characters from the pattern's character set
        String overLongRequestId = "REQ-" + "0".repeat(61);
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId(overLongRequestId)
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("100.00")
                .currency("INR"));

        // A4 covers only missing/empty; A14, A16: the invalid-request problem
        assertProblem(response, 400, "invalid-request", "Invalid request", "the request is invalid",
                "INVALID_REQUEST", true);
        assertThat(response.json("$.invalidParams[*].name"))
                .as("A14: requestId named once, name only (never reason), body: %s", response.body())
                .isEqualTo(List.of("requestId"));
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("A5, A14: a 17-character sourceAccountId is INVALID_REQUEST naming sourceAccountId once")
    void a5_a14_over_long_source_account_id_is_invalid_request_naming_source_account_id_once() {
        // A5: pattern ^ACC-[0-9]{4,12}$, maxLength 16; "ACC-" plus 13 digits = 17 characters
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("REQ-0905")
                .from("ACC-1234567890123")
                .to("ACC-1002")
                .amount("100.00")
                .currency("INR"));

        // A14, A16: the invalid-request problem
        assertProblem(response, 400, "invalid-request", "Invalid request", "the request is invalid",
                "INVALID_REQUEST", true);
        assertThat(response.json("$.invalidParams[*].name"))
                .as("A14: sourceAccountId named once, name only (never reason), body: %s", response.body())
                .isEqualTo(List.of("sourceAccountId"));
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("A4: an empty requestId is treated as missing: REQUEST_ID_REQUIRED")
    void a4_empty_request_id_is_request_id_required() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId("")
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("100.00")
                .currency("INR"));

        // R8-E2-Problem example; no invalidParams (Problem.invalidParams: only for INVALID_REQUEST)
        assertProblem(response, 400, "request-id-required", "Request identifier required",
                "a request identifier is required", "REQUEST_ID_REQUIRED", false);
        assertBalances(Map.of());
    }

    @Test
    @DisplayName("A17 / CONTRACT internal-error: an unexpected failure is INTERNAL_ERROR without internal details")
    void a17_contract_internal_error_without_internal_details() {
        ApiResponse response = transferApi.submit(aTransfer()
                .requestId(FAULT_REQUEST_ID)
                .from("ACC-1001")
                .to("ACC-1002")
                .amount("100.00")
                .currency("INR"));

        // internal-error-Problem example
        assertProblem(response, 500, "internal-error", "Internal error", "an unexpected error occurred",
                "INTERNAL_ERROR", false);
        String body = response.body().toLowerCase(Locale.ROOT);
        assertThat(body).as("A17: no internal details in the body")
                .doesNotContain("exception")
                .doesNotContain("trace")
                .doesNotContain(FaultInjectingTransferRepository.class.getSimpleName().toLowerCase(Locale.ROOT))
                .doesNotContain(FAULT_MESSAGE.toLowerCase(Locale.ROOT));
        assertBalances(Map.of());
    }

    // ---------- assertions ----------

    /** A16, A18: an RFC 9457 problem whose fields are exactly those of the named contract example. */
    private static void assertProblem(ApiResponse response, int status, String typeSlug, String title,
            String detail, String code, boolean withInvalidParams) {
        assertThat(response.status()).as("status, body: %s", response.body()).isEqualTo(status);
        assertThat(response.contentType()).as("A18: content type, body: %s", response.body()).isNotNull();
        assertThat(MediaType.parseMediaType(response.contentType())
                .isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .as("A18: content type %s, body: %s", response.contentType(), response.body()).isTrue();

        List<String> expectedKeys = new ArrayList<>(PROBLEM_FIELDS);
        if (withInvalidParams) {
            expectedKeys.add("invalidParams");
        }
        assertThat(response.jsonKeys()).as("A14, A16: problem fields").containsExactlyInAnyOrderElementsOf(expectedKeys);
        assertThat(response.json("$.type")).as("A16").isEqualTo("https://example.com/problems/" + typeSlug);
        assertThat(response.json("$.title")).as("A16: title of the named example").isEqualTo(title);
        assertThat(response.json("$.status")).as("A16: body status equals HTTP status").isEqualTo(status);
        assertThat(response.json("$.detail")).isEqualTo(detail);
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
