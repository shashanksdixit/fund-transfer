# Technical backlog

Known gaps found during development. Each item names the test that should drive it.
Remove an item only when a test covers it.

| # | Gap | Driven by |
|---|-----|-----------|
| T13 | Flaky test run: unexplained BUILD FAILURE (cycle 2c) | if it recurs, capture logs; check memory |
| T15 | 415/405 (and other framework 4xx) return Spring's default body, not problem+json; the contract defines no such responses | contract decision first, then contract acceptance tests |
| T16 | Security scheme and 401/403 once an authentication story exists (OWASP API2/API8 in .spectral.yaml) | contract decision first, then contract acceptance tests |
| T17 | Rate-limiting decision: 429 problem and rate-limit headers (OWASP API4 in .spectral.yaml) | contract decision first, then contract acceptance tests |
| T18 | Request id fields: maxLength for OWASP API4 (pattern already caps the length; first /contract-change run) | contract decision first, then contract acceptance tests |
| T19 | invalidParams can name the same field twice when it breaks two constraints (pattern and maxLength; already the case for amount) | /contract-change (A14: each request field at most once) then /tdd in ContractViolationHandler (web slice test: over-long amount and requestId each named once) |
