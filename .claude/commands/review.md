---
description: Read-only code review of the branch against CLAUDE.md, the spec, the OpenAPI contract and the backlog
argument-hint: [base branch or commit, default: main]
allowed-tools: Read, Glob, Grep, Bash
---

# Code review (read-only)

Base: $ARGUMENTS (if empty, use `main`).
Scope: everything that changed between the base and the working tree:
`git diff <base>...HEAD --stat`, `git diff <base>...HEAD`, plus uncommitted changes (`git status`, `git diff`).

You are a **reviewer**, not an author. **Do not create, modify or delete any file. Do not commit.**
Allowed shell commands: `git` (read-only: diff, log, show, status), `grep`/`find`, `java -version`, `./mvnw verify`,
`scripts/check-contract.sh` (it writes only to a temporary directory outside the repository).

Review only what is in the diff and the files it touches. Judge the code, not intentions: do not assume a
change is correct because a test or a comment says so.

## Sources of truth (read all first)
1. `CLAUDE.md`: architecture, API-first rules, workflow, conventions, boundaries.
2. `doc/spec/*.md`: rules, examples, decisions (D...), rejection reasons (exact texts).
3. `src/main/resources/openapi/fund-transfer-api.yaml`: design decisions (A...), mapping table, schemas.
4. `doc/backlog.md`: known gaps (do not report a known gap as new; do say if the diff closes or worsens one).

## Checklist
For every point, look for concrete evidence in the diff. Skip a point only if nothing in the diff touches it.

**A. Spec conformance**
- Every acceptance test maps to exactly one spec example (ID in name and @DisplayName), with the example's data.
- Expected values in acceptance tests come from the spec/contract, never from production code.
- Rejection reason texts are identical to the spec's "Rejection reasons" table (character by character).
- Decisions D... of every spec the diff touches are honoured where the code touches them (transfer-funds e.g.
  check order D10/D16, neutral reason D17/D19, decimals D14, no balances in outcomes D13, ...).
- **Spec IDs are unique across specs** (CLAUDE.md): every R, D and Q ID that the diff adds to `doc/spec/` is not
  already used on `main` by any spec (`git show main:doc/spec/<file>` for every spec on main), and continues after
  the highest ID of its kind. A collision is a BLOCKER (contract example keys and test names would become
  ambiguous).
- Test classes follow the naming in CLAUDE.md: `<Feature>AcceptanceIT` (slug in PascalCase) for spec examples,
  `<GeneratedInterface>ContractIT` (e.g. `TransfersApi` -> `TransfersApiContractIT`) for contract-level examples;
  a test of a contract decision references its A-ID, plus the example key if one exists.
- No behaviour exists that no spec example or decision asks for.

**B. Contract conformance (API-first)**
- The web adapter implements the generated interface; no hand-written mappings for contract paths.
- Status codes, `code` values, `type` URIs, media types match the contract's mapping table and its error
  A-decisions.
- The contract validates shape only; no business rule is enforced in the contract or in the web adapter.
- Generated DTOs do not leave `adapter/in/web`.

**C. Architecture (hexagonal) - beyond what ArchUnit checks**
- Each piece of logic sits in the layer that owns the concept (e.g. transfer roles such as source/destination
  belong to the transfer, not to Account; HTTP concepts only in the web adapter; persistence details only in
  the persistence adapter).
- Wiring only in `config`; no Spring in `domain` / `application`.
- Ports are minimal and named after what the application needs, not after a technology.
- Business constants (time zone, decimal places, limits) are defined once.

**D. TDD and test quality**
- Every production change is covered by a test in the diff that would fail without it.
- Tests assert behaviour (state, outcome), not implementation details (call counts, private structure).
- Fakes are verified by a contract test where one exists; test isolation (shared beans, static state).
- No `@Disabled`, no skipped or weakened assertions, no expectation changed without a stated reason.
- Test names and data are readable as the spec example they implement.

**E. Code quality and conventions**
- Money as `Money`/`BigDecimal` (no double), time only through the clock port, unchecked domain exceptions,
  immutability where intended, constructor injection, no Lombok.
- Null handling, error paths, duplication, naming, dead code, leftover debug output, unused imports.

**F. Security and privacy**
- No data about another customer leaks through responses, error details or logs (the privacy decisions of the
  specs involved; transfer-funds: D13, D17, D19).
- No sensitive data in logs; errors do not expose stack traces or internals.

**G. Build health**
- Run `./mvnw verify` once and report unit and acceptance test counts. A red build is a BLOCKER.
- If the diff touches `src/main/resources/openapi/fund-transfer-api.yaml` or `.spectral.yaml`, run
  `scripts/check-contract.sh $(git merge-base HEAD <base>)` once (the merge base, the same base as the reviewed
  diff, not the tip of `<base>`) and report its summary.
  - A Spectral error (exit 1) is a BLOCKER.
  - Compare Spectral warnings **per rule** with the base (the summary's "Spectral per rule (base -> working tree)"
    lines), not only the total: a rule whose count rises is a finding (MINOR) unless the diff adds a backlog
    override for it with a reason; a rule whose count falls is mentioned under "What is good".
  - Every oasdiff ERR must have a matching accepted decision in `doc/api/changelog.md`: an entry whose **oasdiff**
    line names the same rule id for the same property, and whose **Decision** is "accepted by the developer" (or
    "as predicted" with that ERR in its **Prediction**). An ERR without one is a BLOCKER.
  - Exit 3 (tool missing, unknown base) is reported as "contract checks not run", not as a finding.

## Output
1. **Verdict:** `APPROVE`, `APPROVE WITH COMMENTS` or `CHANGES REQUESTED` (any BLOCKER or MAJOR -> changes requested).
2. **Summary:** 3-5 lines: what the diff does, overall quality.
3. **Findings** as a table, most severe first:
   `# | Severity | Checklist | File:line | Finding | Source (CLAUDE.md / Dn / An / backlog Tn) | Suggestion`
   Severities: BLOCKER (wrong behaviour, broken build, rule violated), MAJOR (design flaw, missing test),
   MINOR (quality issue), NIT (style). Every finding must cite file and line and the source it violates.
4. **Backlog:** gaps this diff closes, worsens, or newly reveals (proposed new rows, not written to the file).
5. **What is good:** 2-4 concrete strengths (so they are kept).

Then stop. Do not fix anything.

Note: always add --ignore-cr-at-eol to every git diff command; changes that only affect line endings are not findings.

Note: if the argument is `all`, do not use a diff. Review every tracked file instead (`git ls-files`),
skipping the Maven wrapper (`mvnw`, `mvnw.cmd`, `.mvn/`) and anything under `target/`.
