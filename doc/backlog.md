# Technical backlog

Known gaps found during development. Each item names the test that should drive it.
Remove an item only when a test covers it.

| # | Gap | Driven by |
|---|-----|-----------|
| T13 | Flaky test run: unexplained BUILD FAILURE (cycle 2c) | if it recurs, capture logs; check memory |
| T15 | 415/405 (and other framework 4xx) return Spring's default body, not problem+json; the contract defines no such responses | contract decision first, then contract acceptance tests |
