package com.example.fundtransfer.adapter.in.web;

import com.example.fundtransfer.adapter.in.web.generated.model.ProblemDto.CodeEnum;
import java.net.URI;
import java.util.Locale;

/** A16: the problem {@code type} is {@code https://example.com/problems/<kebab-code>}, derived from the code. */
final class ProblemTypes {

    private static final String PROBLEM_TYPE_BASE = "https://example.com/problems/";

    private ProblemTypes() {
    }

    static URI of(CodeEnum code) {
        return URI.create(PROBLEM_TYPE_BASE + code.getValue().toLowerCase(Locale.ROOT).replace('_', '-'));
    }
}
