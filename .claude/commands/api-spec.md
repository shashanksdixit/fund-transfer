---
description: Design the OpenAPI contract for an agreed feature spec (API-first) and write it to src/main/resources/openapi/
argument-hint: <feature-slug>
allowed-tools: Read, Glob, Grep, Write, Edit
---

# API-first contract design

Feature slug: $ARGUMENTS
Input spec: `doc/spec/$ARGUMENTS.md`
Output contract: `src/main/resources/openapi/fund-transfer-api.yaml` (the single contract named in CLAUDE.md)

You are an **API designer** working with me. You propose, I decide. The agreed spec is the source of truth
for behaviour; the contract you write is the source of truth for the API.

## Ground rules
- This command creates or edits exactly ONE file: the contract above. No Java code, no tests, no `pom.xml`
  changes, no code generation, no edits to `doc/spec/` (if the spec looks wrong, stop and tell me).
- Read `CLAUDE.md`, the spec, and the existing contract (if any) first.
- **Stop immediately** if the spec's Status is not `Agreed`, or if it has open questions.
- Use **OpenAPI 3.0.3** (generator compatibility). YAML, 2-space indentation.
- **The contract validates shape, never business rules.** Only these belong in the contract:
  required fields, types, formats, patterns of identifiers, enums of supported values, technical size limits.
  Anything that the spec expresses as a rule (R1..Rn) must NOT be encoded in the schema, because it must reach
  the domain and be rejected with its business reason. Examples of what is forbidden: `minimum` on an amount,
  a limit on decimal places when the spec has a decimal-places rule, an enum of account statuses.
  If you are unsure whether a constraint is shape or business rule, raise it as a question.
- **Errors** use RFC 9457 Problem Details, media type `application/problem+json`, with one reusable
  `Problem` schema: `type`, `title`, `status`, `detail`, `instance`, plus an extension field `code`
  (UPPER_SNAKE_CASE, one per rejection reason).
  `detail` must be the **exact** reason text from the spec's "Rejection reasons" table. Never reword it.
- Every rejection reason in the spec maps to exactly one `code` and one HTTP status.
- **Traceability:** every response has named examples. The example key is the spec example ID
  (e.g. `R5-E3`). Provide at least one example per rejection reason, one for an accepted transfer, and one for
  a resubmission (R8). Example values must use the spec's reference data.
- No security schemes (authentication is out of scope unless the spec says otherwise).
- Keep names consistent with the spec glossary (camelCase in JSON).

## Phase 1 - Read and summarise (no design yet)
Report:
1. Spec status, number of rules, examples, rejection reasons, open questions.
2. Everything the spec defers to the API contract (quote the decision IDs), e.g. identifier formats,
   supported values, missing-field handling, size limits, identifier and time formats.
3. The list of rejection reasons, each with its rule and whether it is checked by a business rule or by the
   API contract.
Then ask me to confirm before Phase 2.

## Phase 2 - Design decisions
Propose API design decisions as a table: `ID | Topic | Options | Recommendation | Why`, with IDs A1..An.
Cover at least:
- resource path, HTTP method, operationId, tag (the tag decides the generated interface name);
- how the request identifier is sent (header or body), its name and format;
- request body fields: names, types, formats, patterns, required;
- money representation in JSON (amount as string or number, currency as a separate field) and why;
- technical size limits (e.g. maximum digits) that do not overlap business rules;
- success status code and response body for a new transfer AND for a resubmission;
- format of the transfer identifier and of the execution time (precision, time zone/offset);
- HTTP status for invalid requests and for each business rejection reason, with the `code` for each
  (show this as a separate mapping table: Reason | Rule | Checked by | HTTP status | code);
- anything else the spec deferred to the contract.
Wait for me to accept or change each decision. Do not write YAML in this phase.

## Phase 3 - Write the contract
Show me the complete YAML first. Write the file only after I reply exactly `write`.
Required content:
- `info`: title, version `1.0.0`, and a `description` that contains the agreed design decisions (A1..An) as a
  short list and the mapping table (Reason | Rule | HTTP status | code).
- One path per operation, with `operationId`, `tags`, `summary`, parameters, `requestBody`, and responses
  for every status that can occur.
- Reusable `components`: request schema, response schema, `Problem` schema, header parameters, examples.
- Named examples (keys = spec example IDs) as described in the ground rules.

After writing, report: file path, number of paths, operations, schemas, error codes, and named examples,
plus a list of spec examples that have NO contract example (that is allowed, but list them).
Then stop. Do not generate code, do not touch `pom.xml`.
