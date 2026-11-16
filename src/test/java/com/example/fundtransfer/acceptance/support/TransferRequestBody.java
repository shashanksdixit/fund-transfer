package com.example.fundtransfer.acceptance.support;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Builds the JSON body of {@code POST /transfers} as a plain map, so that any field can be omitted.
 * Deliberately not the generated DTO: acceptance tests must not depend on generated code.
 */
public final class TransferRequestBody {

    private final Map<String, Object> fields = new LinkedHashMap<>();

    private TransferRequestBody() {
    }

    public static TransferRequestBody aTransfer() {
        return new TransferRequestBody();
    }

    public TransferRequestBody requestId(String value) {
        return with("requestId", value);
    }

    public TransferRequestBody from(String accountId) {
        return with("sourceAccountId", accountId);
    }

    public TransferRequestBody to(String accountId) {
        return with("destinationAccountId", accountId);
    }

    public TransferRequestBody amount(String value) {
        return with("amount", value);
    }

    public TransferRequestBody currency(String value) {
        return with("currency", value);
    }

    public TransferRequestBody without(String field) {
        fields.remove(field);
        return this;
    }

    public Map<String, Object> body() {
        return new LinkedHashMap<>(fields);
    }

    private TransferRequestBody with(String field, Object value) {
        fields.put(field, value);
        return this;
    }
}
