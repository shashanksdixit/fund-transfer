package com.example.fundtransfer.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.AmountNotPositiveException;
import com.example.fundtransfer.domain.AmountTooManyDecimalsException;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.DailyLimitExceededException;
import com.example.fundtransfer.domain.DestinationAccountCannotReceiveException;
import com.example.fundtransfer.domain.InsufficientFundsException;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.RequestIdAlreadyUsedException;
import com.example.fundtransfer.domain.SameAccountException;
import com.example.fundtransfer.domain.SourceAccountFrozenException;
import com.example.fundtransfer.domain.SourceAccountNotFoundException;
import com.example.fundtransfer.domain.SourceCurrencyMismatchException;
import com.example.fundtransfer.domain.TransferId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(TransferController.class)
@Import(TransferControllerTest.FakeUseCaseConfiguration.class)
class TransferControllerTest {

    private static final String R7_E1_REQUEST = """
            {"requestId":"REQ-0061","sourceAccountId":"ACC-1001","destinationAccountId":"ACC-2001",
             "amount":"1234.56","currency":"INR"}
            """;

    private static final String UNEXPECTED_ERROR_LOG = "ERROR .*" + UnexpectedErrorHandler.class.getSimpleName();

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private CapturingTransferFundsUseCase useCase;

    @BeforeEach
    void resetFake() {
        useCase.reset();
    }

    @Test
    void r7_e1_request_is_passed_to_use_case_as_command() {
        mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST).exchange();

        assertThat(useCase.lastCommand()).isEqualTo(new TransferFundsCommand(
                new RequestId("REQ-0061"),
                new AccountId("ACC-1001"),
                new AccountId("ACC-2001"),
                new BigDecimal("1234.56"),
                Currency.INR));
    }

    @Test
    void r7_e1_result_is_returned_as_201_outcome() {
        useCase.willReturn(new TransferResult(
                new TransferId(UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7")),
                new RequestId("REQ-0061"),
                new AccountId("ACC-1001"),
                new AccountId("ACC-2001"),
                new Money(new BigDecimal("1234.56"), Currency.INR),
                Instant.parse("2026-11-15T04:30:00Z"),
                false));

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(201)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"transferId":"7c9e6679-7425-40de-944b-e07fc1f90ae7","requestId":"REQ-0061",
                         "sourceAccountId":"ACC-1001","destinationAccountId":"ACC-2001","amount":"1234.56",
                         "currency":"INR","status":"ACCEPTED","executedAt":"2026-11-15T10:00:00+05:30"}
                        """);
    }

    @Test
    void r8_e1_replayed_result_is_returned_as_200_outcome() {
        useCase.willReturn(new TransferResult(
                new TransferId(UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7")),
                new RequestId("REQ-0071"),
                new AccountId("ACC-1001"),
                new AccountId("ACC-2001"),
                new Money(new BigDecimal("1000.00"), Currency.INR),
                Instant.parse("2026-11-15T04:30:00Z"),
                true));

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(200)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"transferId":"7c9e6679-7425-40de-944b-e07fc1f90ae7","requestId":"REQ-0071",
                         "sourceAccountId":"ACC-1001","destinationAccountId":"ACC-2001","amount":"1000.00",
                         "currency":"INR","status":"ACCEPTED","executedAt":"2026-11-15T10:00:00+05:30"}
                        """);
    }

    @Test
    void request_id_already_used_is_422_problem() {
        useCase.willThrow(new RequestIdAlreadyUsedException());

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(422)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/request-id-already-used",
                         "title":"Request identifier already used","status":422,
                         "detail":"the request identifier has already been used for a different transfer",
                         "instance":"/transfers","code":"REQUEST_ID_ALREADY_USED"}
                        """);
    }

    @Test
    void amount_not_positive_is_422_problem() {
        useCase.willThrow(new AmountNotPositiveException());

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(422)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/amount-not-positive","title":"Amount not positive",
                         "status":422,"detail":"the amount must be greater than zero","instance":"/transfers",
                         "code":"AMOUNT_NOT_POSITIVE"}
                        """);
    }

    @Test
    void amount_too_many_decimals_is_422_problem() {
        useCase.willThrow(new AmountTooManyDecimalsException());

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(422)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/amount-too-many-decimals",
                         "title":"Amount has too many decimal places","status":422,
                         "detail":"the amount has more than 2 decimal places","instance":"/transfers",
                         "code":"AMOUNT_TOO_MANY_DECIMALS"}
                        """);
    }

    @Test
    void source_account_not_found_is_422_problem() {
        useCase.willThrow(new SourceAccountNotFoundException());

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(422)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/source-account-not-found",
                         "title":"Source account not found","status":422,
                         "detail":"the source account does not exist","instance":"/transfers",
                         "code":"SOURCE_ACCOUNT_NOT_FOUND"}
                        """);
    }

    @Test
    void source_account_frozen_is_422_problem() {
        useCase.willThrow(new SourceAccountFrozenException());

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(422)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/source-account-frozen",
                         "title":"Source account frozen","status":422,
                         "detail":"the source account is frozen","instance":"/transfers",
                         "code":"SOURCE_ACCOUNT_FROZEN"}
                        """);
    }

    @Test
    void destination_account_cannot_receive_is_422_problem() {
        useCase.willThrow(new DestinationAccountCannotReceiveException());

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(422)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/destination-account-cannot-receive",
                         "title":"Destination account cannot receive transfers","status":422,
                         "detail":"the destination account cannot receive transfers","instance":"/transfers",
                         "code":"DESTINATION_ACCOUNT_CANNOT_RECEIVE"}
                        """);
    }

    @Test
    void same_account_is_422_problem() {
        useCase.willThrow(new SameAccountException());

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(422)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/same-account",
                         "title":"Same source and destination account","status":422,
                         "detail":"the source and destination must be different accounts","instance":"/transfers",
                         "code":"SAME_ACCOUNT"}
                        """);
    }

    @Test
    void source_currency_mismatch_is_422_problem() {
        useCase.willThrow(new SourceCurrencyMismatchException());

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(422)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/source-currency-mismatch",
                         "title":"Currency does not match source account","status":422,
                         "detail":"the currency does not match the source account","instance":"/transfers",
                         "code":"SOURCE_CURRENCY_MISMATCH"}
                        """);
    }

    @Test
    void insufficient_funds_is_422_problem() {
        useCase.willThrow(new InsufficientFundsException());

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(422)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/insufficient-funds",
                         "title":"Insufficient funds","status":422,
                         "detail":"insufficient funds in the source account","instance":"/transfers",
                         "code":"INSUFFICIENT_FUNDS"}
                        """);
    }

    @Test
    void daily_limit_exceeded_is_422_problem() {
        useCase.willThrow(new DailyLimitExceededException());

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(422)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/daily-limit-exceeded",
                         "title":"Daily transfer limit exceeded","status":422,
                         "detail":"the daily transfer limit of the source account would be exceeded",
                         "instance":"/transfers","code":"DAILY_LIMIT_EXCEEDED"}
                        """);
    }

    @Test
    void r8_e2_missing_request_id_is_400_request_id_required() {
        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"sourceAccountId":"ACC-1001","destinationAccountId":"ACC-1002",
                         "amount":"100.00","currency":"INR"}
                        """))
                .hasStatus(400)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/request-id-required",
                         "title":"Request identifier required","status":400,
                         "detail":"a request identifier is required","instance":"/transfers",
                         "code":"REQUEST_ID_REQUIRED"}
                        """);
    }

    @Test
    void contract_violation_is_400_invalid_request_with_invalid_params() {
        var response = assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"requestId":"REQ-0901","sourceAccountId":"acc-1001","destinationAccountId":"ACC-1002",
                         "amount":"100.00","currency":"INR"}
                        """))
                .hasStatus(400)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson();
        response.extractingPath("$.type").isEqualTo("https://example.com/problems/invalid-request");
        response.extractingPath("$.title").isEqualTo("Invalid request");
        response.extractingPath("$.status").isEqualTo(400);
        response.extractingPath("$.detail").isEqualTo("the request is invalid");
        response.extractingPath("$.instance").isEqualTo("/transfers");
        response.extractingPath("$.code").isEqualTo("INVALID_REQUEST");
        // A14: clients rely on invalidParams[].name only, never on reason
        response.extractingPath("$.invalidParams[*].name").asArray().containsExactly("sourceAccountId");
    }

    @Test
    void a4_empty_request_id_is_400_request_id_required() {
        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"requestId":"","sourceAccountId":"ACC-1001","destinationAccountId":"ACC-1002",
                         "amount":"100.00","currency":"INR"}
                        """))
                .hasStatus(400)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/request-id-required",
                         "title":"Request identifier required","status":400,
                         "detail":"a request identifier is required","instance":"/transfers",
                         "code":"REQUEST_ID_REQUIRED"}
                        """);
    }

    @Test
    void malformed_request_id_is_400_invalid_request() {
        var response = assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"requestId":"REQ 0001","sourceAccountId":"ACC-1001","destinationAccountId":"ACC-1002",
                         "amount":"100.00","currency":"INR"}
                        """))
                .hasStatus(400)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson();
        response.extractingPath("$.code").isEqualTo("INVALID_REQUEST");
        response.extractingPath("$.invalidParams[*].name").asArray().containsExactly("requestId");
    }

    @Test
    void over_long_amount_is_400_invalid_request_naming_amount_once() {
        // 41 digits break both the amount's pattern and its maxLength (A14: each field named at most once)
        var response = assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"requestId":"REQ-0903","sourceAccountId":"ACC-1001","destinationAccountId":"ACC-1002",
                         "amount":"%s","currency":"INR"}
                        """.formatted("1".repeat(41))))
                .hasStatus(400)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson();
        response.extractingPath("$.code").isEqualTo("INVALID_REQUEST");
        response.extractingPath("$.invalidParams[*].name").asArray().containsExactly("amount");
    }

    @Test
    void over_long_request_id_is_400_invalid_request_naming_request_id_once() {
        // 65 characters from the pattern's character set break both its pattern and maxLength 64 (A3); not empty,
        // so INVALID_REQUEST rather than REQUEST_ID_REQUIRED (A4)
        var response = assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"requestId":"%s","sourceAccountId":"ACC-1001","destinationAccountId":"ACC-1002",
                         "amount":"100.00","currency":"INR"}
                        """.formatted("REQ-" + "0".repeat(61))))
                .hasStatus(400)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson();
        response.extractingPath("$.code").isEqualTo("INVALID_REQUEST");
        response.extractingPath("$.invalidParams[*].name").asArray().containsExactly("requestId");
    }

    @Test
    void a_missing_request_id_wins_over_other_violations() {
        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"sourceAccountId":"acc-1001","destinationAccountId":"ACC-1002",
                         "amount":"100.00","currency":"INR"}
                        """))
                .hasStatus(400)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/request-id-required",
                         "title":"Request identifier required","status":400,
                         "detail":"a request identifier is required","instance":"/transfers",
                         "code":"REQUEST_ID_REQUIRED"}
                        """);
    }

    @Test
    void malformed_json_is_400_invalid_request_without_invalid_params() {
        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"requestId":"REQ-0902","sourceAccountId":"ACC-1001",
                        """))
                .hasStatus(400)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/invalid-request","title":"Invalid request",
                         "status":400,"detail":"the request is invalid","instance":"/transfers",
                         "code":"INVALID_REQUEST"}
                        """);
    }

    @Test
    void unsupported_currency_is_400_invalid_request_naming_currency() {
        var result = mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"requestId":"REQ-0901","sourceAccountId":"ACC-1001","destinationAccountId":"ACC-1002",
                         "amount":"100.00","currency":"EUR"}
                        """).exchange();

        var response = assertThat(result)
                .hasStatus(400)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson();
        response.extractingPath("$.code").isEqualTo("INVALID_REQUEST");
        response.extractingPath("$.detail").isEqualTo("the request is invalid");
        // A14: clients rely on invalidParams[].name only, never on reason
        response.extractingPath("$.invalidParams[*].name").asArray().containsExactly("currency");
        // the reason is fixed text: nothing from Jackson's message or the generated code leaks
        assertThat(result).bodyText()
                .doesNotContain("Dto")
                .doesNotContain("jackson")
                .doesNotContain("Unexpected value")
                .doesNotContain("INR, USD")
                .doesNotContain("EUR");
    }

    @Test
    void amount_as_json_object_is_400_invalid_request_naming_amount() {
        var response = assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"requestId":"REQ-0903","sourceAccountId":"ACC-1001","destinationAccountId":"ACC-1002",
                         "amount":{"value":"100.00"},"currency":"INR"}
                        """))
                .hasStatus(400)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson();
        response.extractingPath("$.code").isEqualTo("INVALID_REQUEST");
        // triangulation: the name comes from the unreadable field, not from a constant
        response.extractingPath("$.invalidParams[*].name").asArray().containsExactly("amount");
    }

    @Test
    void unexpected_failure_is_500_internal_error_without_internal_details() {
        useCase.willThrow(new IllegalStateException("secret-internal-detail"));

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(500)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"type":"https://example.com/problems/internal-error","title":"Internal error",
                         "status":500,"detail":"an unexpected error occurred","instance":"/transfers",
                         "code":"INTERNAL_ERROR"}
                        """);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void unexpected_failure_is_logged_at_error_with_stack_trace(CapturedOutput output) {
        useCase.willThrow(new IllegalStateException("secret-internal-detail"));

        mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST).exchange();

        // operations need the failure and its stack trace server-side; the client does not get them (A17)
        assertThat(output.getAll())
                .containsPattern("ERROR .*" + UnexpectedErrorHandler.class.getSimpleName())
                .contains("java.lang.IllegalStateException: secret-internal-detail")
                .contains("at " + TransferControllerTest.class.getName());
    }

    @Test
    void unsupported_media_type_keeps_springs_415() {
        // the A17 catch-all must not turn framework exceptions that carry a status into 500
        assertThat(mvc.post().uri("/transfers").contentType(MediaType.TEXT_PLAIN).content(R7_E1_REQUEST))
                .hasStatus(415);
    }

    // ERROR with a stack trace is for unexpected failures only: expected outcomes must not reach the catch-all's log.
    // Each test checks the log first, so a misrouted request fails on the log, not only on the status.

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void business_rejection_is_not_logged_at_error(CapturedOutput output) {
        useCase.willThrow(new InsufficientFundsException());

        var result = mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST)
                .exchange();

        assertThat(output.getAll()).doesNotContainPattern(UNEXPECTED_ERROR_LOG);
        assertThat(result).hasStatus(422);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void contract_violation_is_not_logged_at_error(CapturedOutput output) {
        var result = mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"requestId":"REQ-0902","sourceAccountId":"ACC-1001",
                        """).exchange();

        assertThat(output.getAll()).doesNotContainPattern(UNEXPECTED_ERROR_LOG);
        assertThat(result).hasStatus(400);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void framework_4xx_is_not_logged_at_error(CapturedOutput output) {
        var result = mvc.post().uri("/transfers").contentType(MediaType.TEXT_PLAIN).content(R7_E1_REQUEST).exchange();

        assertThat(output.getAll()).doesNotContainPattern(UNEXPECTED_ERROR_LOG);
        assertThat(result).hasStatus(415);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeUseCaseConfiguration {

        @Bean
        CapturingTransferFundsUseCase transferFundsUseCase() {
            return new CapturingTransferFundsUseCase();
        }
    }
}
