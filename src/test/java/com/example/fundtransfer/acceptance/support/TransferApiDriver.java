package com.example.fundtransfer.acceptance.support;

import java.nio.charset.StandardCharsets;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.test.web.servlet.client.ExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Talks to the running application over real HTTP ({@code POST /transfers}).
 */
public class TransferApiDriver {

    private final Environment environment;
    private RestTestClient client;

    public TransferApiDriver(Environment environment) {
        this.environment = environment;
    }

    public ApiResponse submit(TransferRequestBody request) {
        return send(request.body());
    }

    /** Sends the text as the body unchanged (Content-Type application/json): for bodies a map cannot express. */
    public ApiResponse submitRaw(String json) {
        return send(json);
    }

    private ApiResponse send(Object body) {
        ExchangeResult result = client().post()
                .uri("/transfers")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                .body(body)
                .exchange()
                .returnResult();
        byte[] content = result.getResponseBodyContent();
        return new ApiResponse(
                result.getStatus().value(),
                result.getResponseHeaders().getFirst(HttpHeaders.CONTENT_TYPE),
                content == null ? "" : new String(content, StandardCharsets.UTF_8));
    }

    /**
     * Created lazily: the random port is only known once the server has started.
     * {@link SimpleClientHttpRequestFactory} (HttpURLConnection, HTTP/1.1) on purpose: through
     * {@code JdkClientHttpRequestFactory} some POSTs sent their headers but not their body (20 stalls in 4000 probe
     * POSTs; 0 in 4000 with SimpleClientHttpRequestFactory or raw java.net.http), so the server waited 60 s and
     * answered 408.
     */
    private RestTestClient client() {
        if (client == null) {
            String port = environment.getRequiredProperty("local.server.port");
            client = RestTestClient.bindToServer(new SimpleClientHttpRequestFactory())
                    .baseUrl("http://localhost:" + port)
                    .build();
        }
        return client;
    }
}
