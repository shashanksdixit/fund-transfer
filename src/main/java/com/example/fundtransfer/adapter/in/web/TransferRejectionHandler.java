package com.example.fundtransfer.adapter.in.web;

import com.example.fundtransfer.adapter.in.web.generated.model.ProblemDto;
import com.example.fundtransfer.adapter.in.web.generated.model.ProblemDto.CodeEnum;
import com.example.fundtransfer.domain.RejectionReason;
import com.example.fundtransfer.domain.TransferRejectedException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps business rejections to RFC 9457 Problem Details (A15, A16). The reason text comes from the domain.
 *
 * <p>Explicit order before {@link UnexpectedErrorHandler}: advices without {@code @Order} tie at lowest
 * precedence, and a tie would leave the outcome to bean registration order.
 */
@RestControllerAdvice
@Order(0)
class TransferRejectionHandler {

    /** The contract's code and fixed title (A16) for one rejection reason. */
    private record ProblemKind(CodeEnum code, String title) {

        URI type() {
            return ProblemTypes.of(code);
        }
    }

    @ExceptionHandler(TransferRejectedException.class)
    ResponseEntity<ProblemDto> rejected(TransferRejectedException rejection, HttpServletRequest request) {
        RejectionReason reason = rejection.reason();
        ProblemKind kind = kindOf(reason);
        ProblemDto problem = new ProblemDto(
                kind.type(),
                kind.title(),
                HttpStatus.UNPROCESSABLE_CONTENT.value(),
                reason.text(),
                kind.code())
                .instance(request.getRequestURI());
        problem.setInvalidParams(null); // A14: invalidParams only for contract violations (field is @JsonInclude NON_NULL)
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    /** One exhaustive mapping: a new reason without a contract code and title does not compile. */
    private static ProblemKind kindOf(RejectionReason reason) {
        return switch (reason) {
            case REQUEST_ID_ALREADY_USED ->
                    new ProblemKind(CodeEnum.REQUEST_ID_ALREADY_USED, "Request identifier already used");
            case AMOUNT_NOT_POSITIVE -> new ProblemKind(CodeEnum.AMOUNT_NOT_POSITIVE, "Amount not positive");
            case AMOUNT_TOO_MANY_DECIMALS ->
                    new ProblemKind(CodeEnum.AMOUNT_TOO_MANY_DECIMALS, "Amount has too many decimal places");
            case SOURCE_ACCOUNT_NOT_FOUND -> new ProblemKind(CodeEnum.SOURCE_ACCOUNT_NOT_FOUND, "Source account not found");
            case SOURCE_ACCOUNT_FROZEN -> new ProblemKind(CodeEnum.SOURCE_ACCOUNT_FROZEN, "Source account frozen");
            case DESTINATION_ACCOUNT_CANNOT_RECEIVE -> new ProblemKind(CodeEnum.DESTINATION_ACCOUNT_CANNOT_RECEIVE,
                    "Destination account cannot receive transfers");
            case SAME_ACCOUNT -> new ProblemKind(CodeEnum.SAME_ACCOUNT, "Same source and destination account");
            case SOURCE_CURRENCY_MISMATCH ->
                    new ProblemKind(CodeEnum.SOURCE_CURRENCY_MISMATCH, "Currency does not match source account");
            case INSUFFICIENT_FUNDS -> new ProblemKind(CodeEnum.INSUFFICIENT_FUNDS, "Insufficient funds");
            case DAILY_LIMIT_EXCEEDED -> new ProblemKind(CodeEnum.DAILY_LIMIT_EXCEEDED, "Daily transfer limit exceeded");
        };
    }
}
