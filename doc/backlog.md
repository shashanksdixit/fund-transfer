# Technical backlog

Known gaps found during development. Each item names the test that should drive it.
Remove an item only when a test covers it.

| # | Gap | Driven by |
|---|-----|-----------|
| T13 | Flaky test run: unexplained BUILD FAILURE (cycle 2c) | if it recurs, capture logs; check memory |
| T15 | 415/405 (and other framework 4xx) return Spring's default body, not problem+json; the contract defines no such responses | contract decision first, then contract acceptance tests |
| T16 | Security scheme and 401/403 once an authentication story exists (OWASP API2/API8 in .spectral.yaml) | contract decision first, then contract acceptance tests |
| T17 | Rate-limiting decision: 429 problem and rate-limit headers (OWASP API4 in .spectral.yaml) | contract decision first, then contract acceptance tests |
| T20 | TestClock reset value is hard-wired to the transfer-funds reference data (TestClock.SPEC_NOW); CLAUDE.md requires the value from each acceptance class own spec | first /atdd of a second feature (reverse-transfer) |
| T21 | invalidParams reason follows the request locale (Accept-Language); decide via /contract-change: fixed English text per constraint code, or document it in A14 | slice test with Accept-Language: de |
| T22 | 408 after ~60 s recurred once with SimpleClientHttpRequestFactory (r1_e3, 2026-11-27): the JDK-factory fix (32796ea) reduced the stalls but may not have removed them; Failsafe JVM 27832, first request of TransferFundsAcceptanceIT reached the server at 15:12:42.368 (DispatcherServlet init on o-auto-1-exec-1), 408 body timestamp 15:13:42.747 (60.38 s later), Spring Boot's default error body (not problem+json), no server log line between the two (no "I/O error while reading input message"), test took 63.18 s; the next verify on the same tree was green | on the next occurrence: capture client and server timing for that request (temporary logging), compare with the T12 probe; keep the harness unchanged until the cause is known. Hypothesis: the first request of a fresh JVM (the DispatcherServlet init at 15:12:42.368 precedes the 408 by 60.38 s, matching Tomcat's 60 s timeout; T12 also once stalled on a JVM's first request); the T12 probe only tested a warm JVM. Test: many fresh JVMs, each sending one POST as its first request, with SimpleClientHttpRequestFactory. Log kept outside the repository: ~/fund-transfer-evidence/t22-verify-2026-11-27.log |
| T23 | No supported path for MAJOR contract changes (versioning, v1 and v2 side by side, deprecation); /contract-change stops at MAJOR | the first real MAJOR requirement: decide one or two contract files, then extend the commands |
