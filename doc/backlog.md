# Technical backlog

Known gaps found during development. Each item names the test that should drive it.
Remove an item only when a test covers it.

| # | Gap | Driven by |
|---|-----|-----------|
| T1 | executedAt must have second precision (A13); live clock has sub-second precision | contract acceptance test: TestClock at 10:00:00.123 expects 2026-11-15T10:00:00+05:30 |
| T2 | Bank time zone Asia/Kolkata defined twice (TransferConfiguration, TransferController) | refactor during R6 (day boundary needs the zone in the domain) |
| T4 | Accepted transfers are not stored | R6 (daily total) and R8 (idempotency) |
| T7 | Contract-level errors: 400 INVALID_REQUEST must have invalidParams; empty requestId must give REQUEST_ID_REQUIRED (A4). Business 422s already omit invalidParams (R1 tests) | contract acceptance tests |
| T8 | Concurrent transfers on the same account can overdraw (lost update, no locking yet) | decide optimistic (@Version) vs pessimistic locking after R5; concurrency integration test |
| T9 | MERGE GATE: until R4-R5 exist, currencies can be mixed (now fails loudly with 500, see Money invariant) and overdrafts are possible | R4-E2, R5-E3 acceptance tests; do not merge to main before they are green |
| T10 | A17: unexpected errors return Spring's default body, not 500 INTERNAL_ERROR problem+json | contract acceptance test |
