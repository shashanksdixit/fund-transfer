package com.example.fundtransfer.adapter.in.web;

import com.example.fundtransfer.adapter.in.web.generated.model.InvalidParamDto;
import com.example.fundtransfer.adapter.in.web.generated.model.ProblemDto;
import com.example.fundtransfer.adapter.in.web.generated.model.ProblemDto.CodeEnum;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps requests refused by the API contract ({@code @Valid} on the generated interface) to RFC 9457 Problem
 * Details (A4, A14, A16).
 */
@RestControllerAdvice
class ContractViolationHandler {

    /** The kinds of contract violation the API distinguishes (A4, A14). */
    private enum ContractViolation { REQUEST_ID_REQUIRED, INVALID_REQUEST }

    /** The contract's code, fixed title (A16) and detail for one kind of violation. */
    private record ProblemKind(CodeEnum code, String title, String detail) {

        URI type() {
            return ProblemTypes.of(code);
        }
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDto> invalid(MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<FieldError> errors = exception.getBindingResult().getFieldErrors();
        ContractViolation violation = classify(errors);
        ProblemKind kind = kindOf(violation);
        ProblemDto problem = new ProblemDto(
                kind.type(),
                kind.title(),
                HttpStatus.BAD_REQUEST.value(),
                kind.detail(),
                kind.code())
                .instance(request.getRequestURI());
        // A14: invalidParams only for INVALID_REQUEST (field is @JsonInclude NON_NULL)
        problem.setInvalidParams(violation == ContractViolation.INVALID_REQUEST ? invalidParams(errors) : null);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    private static ContractViolation classify(List<FieldError> errors) {
        boolean requestIdMissing = errors.stream().anyMatch(ContractViolationHandler::isMissingRequestId);
        return requestIdMissing ? ContractViolation.REQUEST_ID_REQUIRED : ContractViolation.INVALID_REQUEST;
    }

    /** A4: an empty request identifier counts as missing; a malformed one is an ordinary violation (A14). */
    private static boolean isMissingRequestId(FieldError error) {
        return error.getField().equals("requestId")
                && (error.getRejectedValue() == null || "".equals(error.getRejectedValue()));
    }

    private static List<InvalidParamDto> invalidParams(List<FieldError> errors) {
        return errors.stream()
                .map(error -> new InvalidParamDto(error.getField(), error.getDefaultMessage()))
                .toList();
    }

    /** One exhaustive mapping: a new kind of violation without a contract code and title does not compile. */
    private static ProblemKind kindOf(ContractViolation violation) {
        return switch (violation) {
            case REQUEST_ID_REQUIRED -> new ProblemKind(CodeEnum.REQUEST_ID_REQUIRED, "Request identifier required",
                    "a request identifier is required");
            case INVALID_REQUEST -> new ProblemKind(CodeEnum.INVALID_REQUEST, "Invalid request",
                    "the request is invalid");
        };
    }
}
