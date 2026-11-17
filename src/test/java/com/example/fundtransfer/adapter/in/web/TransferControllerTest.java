package com.example.fundtransfer.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.TransferId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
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

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private CapturingTransferFundsUseCase useCase;

    @Test
    void r7_e1_request_is_passed_to_use_case_as_command() {
        mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST).exchange();

        assertThat(useCase.lastCommand()).isEqualTo(new TransferFundsCommand(
                new RequestId("REQ-0061"),
                new AccountId("ACC-1001"),
                new AccountId("ACC-2001"),
                new Money(new BigDecimal("1234.56"), Currency.INR)));
    }

    @Test
    void r7_e1_result_is_returned_as_201_outcome() {
        useCase.willReturn(new TransferResult(
                new TransferId(UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7")),
                new RequestId("REQ-0061"),
                new AccountId("ACC-1001"),
                new AccountId("ACC-2001"),
                new Money(new BigDecimal("1234.56"), Currency.INR),
                Instant.parse("2026-11-15T04:30:00Z")));

        assertThat(mvc.post().uri("/transfers").contentType(MediaType.APPLICATION_JSON).content(R7_E1_REQUEST))
                .hasStatus(201)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .bodyJson().isStrictlyEqualTo("""
                        {"transferId":"7c9e6679-7425-40de-944b-e07fc1f90ae7","requestId":"REQ-0061",
                         "sourceAccountId":"ACC-1001","destinationAccountId":"ACC-2001","amount":"1234.56",
                         "currency":"INR","status":"ACCEPTED","executedAt":"2026-11-15T10:00:00+05:30"}
                        """);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeUseCaseConfiguration {

        @Bean
        CapturingTransferFundsUseCase transferFundsUseCase() {
            return new CapturingTransferFundsUseCase();
        }
    }
}
