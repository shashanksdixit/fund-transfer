# API changelog

Newest first. Written by /contract-change.

## 1.0.1 - 2026-11-25
- **Change:** `maxLength` 64 on `RequestId` and `maxLength` 16 on `AccountId` (OWASP API4 string-limit), equal to the
  caps their patterns already enforce; A3 and A5 state the limit.
- **Classification:** PATCH - the patterns `^[A-Za-z0-9-]{1,64}$` and `^ACC-[0-9]{4,12}$` already cap the length at
  the same values, so no request valid under 1.0.0 is rejected.
- **oasdiff:** breaking: 2 ERR (`request-property-max-length-set` on `requestId` and on `AccountId` via
  `destinationAccountId`/`sourceAccountId`), 0 WARN; changelog: those 2 ERR plus 5 INFO (`api-version-changed`,
  4x `response-property-max-length-set` for 200 and 201).
- **Decision:** accepted by the developer: the existing patterns already cap the length at the same value (requestId 64, account ids 16), so no request that passes today is rejected; the ERR is structural: oasdiff cannot see that the pattern already enforces the same limit
- **Backlog:** T18 addressed; closes when a contract acceptance test for an over-length `requestId` / account id
  (400 `INVALID_REQUEST`, `invalidParams[].name`) is green.
