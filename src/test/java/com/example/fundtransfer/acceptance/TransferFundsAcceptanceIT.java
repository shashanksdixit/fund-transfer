package com.example.fundtransfer.acceptance;

import static com.example.fundtransfer.acceptance.support.TransferRequestBody.aTransfer;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.fundtransfer.acceptance.support.AcceptanceTestBase;
import com.example.fundtransfer.acceptance.support.ApiResponse;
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

    @BeforeEach
    void givenReferenceData() {
        accounts.givenReferenceAccounts();
    }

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

        assertThat(response.status()).as("A10: new transfer, body: %s", response.body()).isEqualTo(201);
        assertThat(MediaType.parseMediaType(response.contentType()).isCompatibleWith(MediaType.APPLICATION_JSON))
                .as("A18: content type %s", response.contentType()).isTrue();

        assertThat(response.jsonKeys()).as("A11 / D13: outcome fields only, never a balance")
                .containsExactlyInAnyOrder("transferId", "requestId", "sourceAccountId", "destinationAccountId",
                        "amount", "currency", "status", "executedAt");
        String transferId = (String) response.json("$.transferId");
        assertThat(UUID.fromString(transferId).toString()).as("A12: transferId is a UUID")
                .isEqualToIgnoringCase(transferId);
        assertThat(response.json("$.requestId")).isEqualTo("REQ-0061");
        assertThat(response.json("$.sourceAccountId")).isEqualTo("ACC-1001");
        assertThat(response.json("$.destinationAccountId")).isEqualTo("ACC-2001");
        assertThat(response.json("$.amount")).isEqualTo("1234.56");
        assertThat(response.json("$.currency")).isEqualTo("INR");
        assertThat(response.json("$.status")).isEqualTo("ACCEPTED");
        assertThat(response.json("$.executedAt")).as("A13").isEqualTo("2026-11-15T10:00:00+05:30");

        assertThat(accounts.balanceOf("ACC-1001")).isEqualTo("98765.44 INR");
        assertThat(accounts.balanceOf("ACC-2001")).isEqualTo("3234.56 INR");
        assertThat(accounts.balanceOf("ACC-1002")).as("unchanged").isEqualTo("5000.00 INR");
        assertThat(accounts.balanceOf("ACC-3001")).as("unchanged").isEqualTo("1000.00 INR");
        assertThat(accounts.balanceOf("ACC-4001")).as("unchanged").isEqualTo("1000.00 USD");
    }
}
