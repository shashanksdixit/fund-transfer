package com.example.fundtransfer.adapter.in.web;

import com.example.fundtransfer.adapter.in.web.generated.model.ProblemDto;
import com.example.fundtransfer.adapter.in.web.generated.model.ProblemDto.CodeEnum;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * A17: any failure no other advice maps becomes 500 INTERNAL_ERROR, without internal details (A16).
 * Lowest precedence: Spring asks advices in order and takes the first with a matching handler, so this catch-all
 * must come after the specific advices.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
class UnexpectedErrorHandler {

    private static final Logger LOG = LoggerFactory.getLogger(UnexpectedErrorHandler.class);

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDto> unexpected(Exception exception, HttpServletRequest request) throws Exception {
        if (exception instanceof ErrorResponse) {
            // a framework exception that carries its own status (415, 405, ...): rethrowing the same exception
            // lets Spring's DefaultHandlerExceptionResolver answer it instead of turning it into a 500
            throw exception;
        }
        // operations need the failure with its stack trace; the client gets none of it (A17)
        LOG.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), exception);
        ProblemDto problem = new ProblemDto(
                ProblemTypes.of(CodeEnum.INTERNAL_ERROR),
                "Internal error",
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "an unexpected error occurred",
                CodeEnum.INTERNAL_ERROR)
                .instance(request.getRequestURI());
        problem.setInvalidParams(null); // A14: invalidParams only for contract violations (field is @JsonInclude NON_NULL)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
