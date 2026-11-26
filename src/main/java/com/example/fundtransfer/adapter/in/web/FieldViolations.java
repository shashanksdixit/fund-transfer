package com.example.fundtransfer.adapter.in.web;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.validation.FieldError;

/** A14: each request field is named at most once in {@code invalidParams}, even when it breaks several constraints. */
final class FieldViolations {

    private FieldViolations() {
    }

    /**
     * One violation per field, sorted by field name so the whole response is stable. The surviving violation is the
     * first by constraint name ({@link FieldError#getCode()}, e.g. "Pattern" before "Size"), so the choice depends
     * neither on the validator's order nor on the locale of its messages.
     */
    static List<FieldError> onePerField(List<FieldError> errors) {
        Map<String, FieldError> onePerField = new TreeMap<>();
        errors.stream()
                .sorted(Comparator.comparing(FieldError::getCode))
                .forEach(error -> onePerField.putIfAbsent(error.getField(), error));
        return List.copyOf(onePerField.values());
    }
}
