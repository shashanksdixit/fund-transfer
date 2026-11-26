package com.example.fundtransfer.adapter.in.web;

import com.example.fundtransfer.adapter.in.web.generated.model.InvalidParamDto;
import com.example.fundtransfer.adapter.in.web.generated.model.ProblemDto;
import com.example.fundtransfer.adapter.in.web.generated.model.ProblemDto.CodeEnum;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tools.jackson.core.JacksonException;

/**
 * Maps requests refused by the API contract ({@code @Valid} on the generated interface) to RFC 9457 Problem
 * Details (A4, A14, A16).
 *
 * <p>Explicit order before {@link UnexpectedErrorHandler}: advices without {@code @Order} tie at lowest
 * precedence, and a tie would leave the outcome to bean registration order.
 */
@RestControllerAdvice
@Order(0)
class ContractViolationHandler {

    private static final String UNREADABLE_VALUE_REASON = "has an invalid value";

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
        // A14: invalidParams only for INVALID_REQUEST (field is @JsonInclude NON_NULL)
        return problem(violation, violation == ContractViolation.INVALID_REQUEST ? invalidParams(errors) : null,
                request);
    }

    /** A14: a body that cannot be read as a transfer request. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDto> notReadable(HttpMessageNotReadableException exception, HttpServletRequest request) {
        return problem(ContractViolation.INVALID_REQUEST, unreadableParam(exception).orElse(null), request);
    }

    /**
     * A14: names the field Jackson could not read (last property name in its path). Without a path (e.g. a body
     * that cannot be parsed) no field can be named. The reason is fixed text: Jackson's message would leak
     * generated class names and the enum's allowed values.
     */
    private static Optional<List<InvalidParamDto>> unreadableParam(HttpMessageNotReadableException exception) {
        if (!(exception.getCause() instanceof JacksonException jackson)) {
            return Optional.empty();
        }
        return jackson.getPath().reversed().stream()
                .map(JacksonException.Reference::getPropertyName)
                .filter(Objects::nonNull)
                .findFirst()
                .map(name -> List.of(new InvalidParamDto(name, UNREADABLE_VALUE_REASON)));
    }

    private static ResponseEntity<ProblemDto> problem(ContractViolation violation,
            List<InvalidParamDto> invalidParams, HttpServletRequest request) {
        ProblemKind kind = kindOf(violation);
        ProblemDto problem = new ProblemDto(
                kind.type(),
                kind.title(),
                HttpStatus.BAD_REQUEST.value(),
                kind.detail(),
                kind.code())
                .instance(request.getRequestURI());
        problem.setInvalidParams(invalidParams);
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

    /**
     * A14: the reason is the validator's message (e.g. the pattern a field must match). Unlike Jackson's message it
     * only repeats the public contract, and clients rely on {@code invalidParams[].name} only. Each field is named
     * once ({@link FieldViolations#onePerField}).
     */
    private static List<InvalidParamDto> invalidParams(List<FieldError> errors) {
        return FieldViolations.onePerField(errors).stream()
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
