package com.example.fundtransfer.adapter.in.web;

import com.example.fundtransfer.adapter.in.web.generated.api.TransfersApi;
import com.example.fundtransfer.adapter.in.web.generated.model.CurrencyDto;
import com.example.fundtransfer.adapter.in.web.generated.model.TransferOutcomeDto;
import com.example.fundtransfer.adapter.in.web.generated.model.TransferRequestDto;
import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter for {@code POST /transfers}: maps the generated DTOs to the use case's command and result.
 */
@RestController
public class TransferController implements TransfersApi {

    /** A13: executedAt is rendered with the Asia/Kolkata offset (+05:30). */
    private static final ZoneId BANK_ZONE = ZoneId.of("Asia/Kolkata");

    private final TransferFundsUseCase transferFunds;

    TransferController(TransferFundsUseCase transferFunds) {
        this.transferFunds = transferFunds;
    }

    @Override
    public ResponseEntity<TransferOutcomeDto> transferFunds(TransferRequestDto request) {
        TransferResult result = transferFunds.transfer(toCommand(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(toOutcome(result));
    }

    private static TransferFundsCommand toCommand(TransferRequestDto request) {
        return new TransferFundsCommand(
                new RequestId(request.getRequestId()),
                new AccountId(request.getSourceAccountId()),
                new AccountId(request.getDestinationAccountId()),
                new Money(new BigDecimal(request.getAmount()), Currency.valueOf(request.getCurrency().name())));
    }

    private static TransferOutcomeDto toOutcome(TransferResult result) {
        return new TransferOutcomeDto(
                result.transferId().value(),
                result.requestId().value(),
                result.sourceAccountId().value(),
                result.destinationAccountId().value(),
                result.amount().amount().toPlainString(),
                CurrencyDto.valueOf(result.amount().currency().name()),
                TransferOutcomeDto.StatusEnum.ACCEPTED,
                OffsetDateTime.ofInstant(result.executedAt(), BANK_ZONE));
    }
}
