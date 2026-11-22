# Technical backlog

Known gaps found during development. Each item names the test that should drive it.
Remove an item only when a test covers it.

| # | Gap | Driven by |
|---|-----|-----------|
| T11 | TransferPersistenceAdapter filters on currency, the in-memory fake does not; the contract test does not pin it | remove the redundant currency condition (R4 guarantees it) or add a contract test |
| T12 | (parked) Intermittent 408 Request Timeout in acceptance tests (seen in R2-E3 and once on the first request of the JVM): server waits ~60 s for a POST body that never fully arrives (`HttpMessageNotReadableException: I/O error while reading input message`). Findings: TransferApiDriver uses `RestTestClient.bindToServer()` with no request factory; no Apache/Jetty/Reactor client on the test classpath, so Spring's default client is used, expected to be the JDK HttpClient (HTTP/2 default, h2c upgrade on http://) - not yet verified at runtime; no Tomcat timeout configured, so the 60 s default applies | next: verify factory + `Upgrade: h2c` headers with a temporary filter, baseline 5 runs of TransferFundsAcceptanceIT, if confirmed force HTTP/1.1 in TransferApiDriver (JdkClientHttpRequestFactory), repeat 5 runs and compare 408 counts. After T7, a stalled body may surface as 400 INVALID_REQUEST (HttpMessageNotReadableException with an I/O cause) instead of 408; look for 'I/O error while reading input message' in the server log. Evidence 2026-11-22 (T1/T7/T10 run): 2 full `./mvnw verify` runs, 0 occurrences of 408 or 'I/O error while reading input message' |
| T13 | Flaky test run: unexplained BUILD FAILURE (cycle 2c) | if it recurs, capture logs; check memory |
| T14 | TransferPersistenceAdapter.save merges when a transfer id already exists (assigned id -> Spring Data treats save as merge), silently overwriting the row instead of failing | persistence contract test: saving a second transfer with an existing transfer id is rejected (Persistable/isNew or persist instead of merge) |
| T15 | 415/405 (and other framework 4xx) return Spring's default body, not problem+json; the contract defines no such responses | contract decision first, then contract acceptance tests |
