# API changelog

Newest first. Written by /contract-change.

## 1.0.4 - 2026-11-27
- **Change:** the contract's texts become feature-agnostic: the `info.description` intro points to the agreed specs
  in `doc/spec/` (one per feature, each operation's description names its spec) instead of transfer-funds only;
  the `POST /transfers` description names its spec (`doc/spec/transfer-funds.md`, R1-R8); the example-key note
  states that spec example IDs are unique across all specs, so keys need no feature prefix. No A-decision touched.
- **Classification:** PATCH - documentation only: no schema, request or response structure changes; the only
  generated-code change is the `transferFunds` Javadoc.
- **Prediction:** PATCH; oasdiff: none from this change; generated code: `TransfersApi.java` Javadoc description line
  gains "Specified in doc/spec/transfer-funds.md (R1-R8).", the five DTOs unchanged.
- **oasdiff:** breaking: none from this change (against main: the 2 ERR `request-property-max-length-set` from 1.0.1,
  already accepted there); changelog against main: those 2 ERR plus 5 INFO (`api-version-changed`,
  4x `response-property-max-length-set` from 1.0.1); description changes are not reported by oasdiff.
- **Decision:** as predicted.
- **Backlog:** none.

## 1.0.3 - 2026-11-26
- **Change:** the `over-long-amount-Problem` example's `invalidParams[0].reason` now shows what the API returns for a
  41-digit amount (`must match "^-?[0-9]{1,15}(\.[0-9]+)?$"`, the `@Pattern` message, which survives because
  violations are chosen by constraint name, Pattern before Size) instead of the `@Size` message. Example value only;
  A14 still does not promise which reason survives, and clients rely on `invalidParams[].name` only.
- **Classification:** PATCH - documentation only: no schema, request or response structure changes; generated code
  unchanged.
- **Prediction:** PATCH; oasdiff: none from this change; generated code: unchanged (backfilled 2026-11-26).
- **oasdiff:** breaking: none from this change (against main: the 2 ERR `request-property-max-length-set` from 1.0.1,
  already accepted there); changelog against main: those 2 ERR plus 5 INFO (`api-version-changed`,
  4x `response-property-max-length-set` from 1.0.1); example values are not tracked by oasdiff.
- **Decision:** as predicted.
- **Backlog:** none.

## 1.0.2 - 2026-11-26
- **Change:** A14 and `Problem.invalidParams` state that each request field is named at most once, even when it
  breaks several constraints (e.g. pattern and `maxLength`); new contract-level example `over-long-amount-Problem`
  (41-digit amount named once); `over-long-amount` added to the contract-level example keys (info.description and
  `ft-example-key-traceable` in `.spectral.yaml`, approved by the developer).
- **Classification:** PATCH - no schema structure changes, the request side is unchanged, and the set of names in
  `invalidParams` stays the same (only duplicate entries go away); A14 already tells clients to rely on
  `invalidParams[].name` only.
- **Prediction:** PATCH; oasdiff: none from this change; generated code: not recorded (backfilled 2026-11-26).
- **oasdiff:** breaking: none from this change (against main: the 2 ERR `request-property-max-length-set` from 1.0.1,
  already accepted there); changelog against 1.0.1: 1 INFO (`api-version-changed`).
- **Decision:** as predicted (classification, oasdiff); generated code not recorded (backfilled).
- **Backlog:** T19 addressed; closes when a web slice test in `TransferControllerTest` (over-long `amount` and
  over-long `requestId` each named once) and a contract acceptance test for `over-long-amount` are green.

## 1.0.1 - 2026-11-25
- **Change:** `maxLength` 64 on `RequestId` and `maxLength` 16 on `AccountId` (OWASP API4 string-limit), equal to the
  caps their patterns already enforce; A3 and A5 state the limit. Also, unversioned in 2a4fd69: `info.contact`,
  `servers[0].x-internal` (backfilled).
- **Classification:** PATCH - the patterns `^[A-Za-z0-9-]{1,64}$` and `^ACC-[0-9]{4,12}$` already cap the length at
  the same values, so no request valid under 1.0.0 is rejected.
- **Prediction:** PATCH; oasdiff: WARN `request-property-max-length-set`; generated code: not recorded (backfilled
  2026-11-26, from the developer; not recorded in the repository at the time).
- **oasdiff:** breaking: 2 ERR (`request-property-max-length-set` on `requestId` and on `AccountId` via
  `destinationAccountId`/`sourceAccountId`), 0 WARN; changelog: those 2 ERR plus 5 INFO (`api-version-changed`,
  4x `response-property-max-length-set` for 200 and 201).
- **Decision:** accepted by the developer: the existing patterns already cap the length at the same value (requestId 64, account ids 16), so no request that passes today is rejected; the ERR is structural: oasdiff cannot see that the pattern already enforces the same limit
- **Backlog:** T18 addressed; closes when a contract acceptance test for an over-length `requestId` / account id
  (400 `INVALID_REQUEST`, `invalidParams[].name`) is green.
