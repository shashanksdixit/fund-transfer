package com.example.fundtransfer.adapter.in.web;

import com.example.fundtransfer.adapter.in.web.generated.model.ProblemDto;
import com.example.fundtransfer.domain.RejectionReason;
import com.example.fundtransfer.domain.TransferRejectedException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps business rejections to RFC 9457 Problem Details (A15, A16). The reason text comes from the domain.
 */
@RestControllerAdvice
class TransferRejectionHandler {

    private static final String PROBLEM_TYPE_BASE = "https://example.com/problems/";

    @ExceptionHandler(TransferRejectedException.class)
    ResponseEntity<ProblemDto> rejected(TransferRejectedException rejection, HttpServletRequest request) {
        RejectionReason reason = rejection.reason();
        ProblemDto problem = new ProblemDto(
                URI.create(PROBLEM_TYPE_BASE + reason.name().toLowerCase(Locale.ROOT).replace('_', '-')),
                titleOf(reason),
                HttpStatus.UNPROCESSABLE_CONTENT.value(),
                reason.text(),
                ProblemDto.CodeEnum.valueOf(reason.name()))
                .instance(request.getRequestURI());
        problem.setInvalidParams(null); // A16: absent for business rejections (field is @JsonInclude NON_NULL)
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    /** Short, fixed summary per problem type (A16); exhaustive, so a new reason without a title does not compile. */
    private static String titleOf(RejectionReason reason) {
        return switch (reason) {
            case AMOUNT_NOT_POSITIVE -> "Amount not positive";
            case AMOUNT_TOO_MANY_DECIMALS -> "Amount has too many decimal places";
            case SOURCE_ACCOUNT_NOT_FOUND -> "Source account not found";
            case SOURCE_ACCOUNT_FROZEN -> "Source account frozen";
            case DESTINATION_ACCOUNT_CANNOT_RECEIVE -> "Destination account cannot receive transfers";
        };
    }
}
