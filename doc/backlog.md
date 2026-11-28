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
