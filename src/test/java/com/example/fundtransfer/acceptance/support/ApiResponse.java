package com.example.fundtransfer.acceptance.support;

import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import java.util.Set;

/**
 * Raw HTTP response as seen on the wire: status, content type and body text.
 */
public record ApiResponse(int status, String contentType, String body) {

    /** Reads a value from the raw JSON body. */
    public Object json(String jsonPath) {
        return JsonPath.read(body, jsonPath);
    }

    /** Top-level field names of the JSON body. */
    public Set<String> jsonKeys() {
        Map<String, Object> root = JsonPath.read(body, "$");
        return root.keySet();
    }
}
