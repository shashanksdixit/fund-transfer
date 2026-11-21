# Technical backlog

Known gaps found during development. Each item names the test that should drive it.
Remove an item only when a test covers it.

| # | Gap | Driven by |
|---|-----|-----------|
| T1 | executedAt must have second precision (A13); live clock has sub-second precision | contract acceptance test: TestClock at 10:00:00.123 expects 2026-11-15T10:00:00+05:30 |
| T4 | R8 needs stored transfers looked up by request id | R8 (idempotency) acceptance tests |
| T7 | Contract-level errors: 400 INVALID_REQUEST must have invalidParams; empty requestId must give REQUEST_ID_REQUIRED (A4). Business 422s already omit invalidParams (R1 tests) | contract acceptance tests |
| T10 | A17: unexpected errors (incl. optimistic-lock failure after 3 retries) return Spring's default body, not 500 INTERNAL_ERROR problem+json | contract acceptance test |
| T11 | TransferPersistenceAdapter filters on currency, the in-memory fake does not; the contract test does not pin it | remove the redundant currency condition (R4 guarantees it) or add a contract test |
| T12 | Flaky test runs: unexplained BUILD FAILURE (cycle 2c) and a 408 Request Timeout in R2-E3 | if it recurs, capture logs; check memory, Tomcat timeouts, RestTestClient settings |
