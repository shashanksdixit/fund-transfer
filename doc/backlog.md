# Technical backlog

Known gaps found during development. Each item names the test that should drive it.
Remove an item only when a test covers it.

| # | Gap | Driven by |
|---|-----|-----------|
| T1 | executedAt must have second precision (A13); live clock has sub-second precision | contract acceptance test: TestClock at 10:00:00.123 expects 2026-11-15T10:00:00+05:30 |
| T7 | Not-readable requests -> 400 INVALID_REQUEST with invalidParams: malformed JSON, and an unsupported currency (e.g. EUR) which fails enum deserialization (HttpMessageNotReadableException), invalidParams name "currency"; plus contract acceptance tests for invalid-currency and empty requestId | contract acceptance tests + web slice tests |
| T10 | A17: unexpected errors (incl. optimistic-lock failure and DuplicateRequestIdException after 3 attempts) return Spring's default body, not 500 INTERNAL_ERROR problem+json | contract acceptance test |
| T11 | TransferPersistenceAdapter filters on currency, the in-memory fake does not; the contract test does not pin it | remove the redundant currency condition (R4 guarantees it) or add a contract test |
| T12 | (parked) Intermittent 408 Request Timeout in acceptance tests (seen in R2-E3 and once on the first request of the JVM): server waits ~60 s for a POST body that never fully arrives (`HttpMessageNotReadableException: I/O error while reading input message`). Findings: TransferApiDriver uses `RestTestClient.bindToServer()` with no request factory; no Apache/Jetty/Reactor client on the test classpath, so Spring's default client is used, expected to be the JDK HttpClient (HTTP/2 default, h2c upgrade on http://) - not yet verified at runtime; no Tomcat timeout configured, so the 60 s default applies | next: verify factory + `Upgrade: h2c` headers with a temporary filter, baseline 5 runs of TransferFundsAcceptanceIT, if confirmed force HTTP/1.1 in TransferApiDriver (JdkClientHttpRequestFactory), repeat 5 runs and compare 408 counts |
| T13 | Flaky test run: unexplained BUILD FAILURE (cycle 2c) | if it recurs, capture logs; check memory |
| T14 | TransferPersistenceAdapter.save merges when a transfer id already exists (assigned id -> Spring Data treats save as merge), silently overwriting the row instead of failing | persistence contract test: saving a second transfer with an existing transfer id is rejected (Persistable/isNew or persist instead of merge) |
