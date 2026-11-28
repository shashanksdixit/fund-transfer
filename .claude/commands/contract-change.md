---
description: Change the existing OpenAPI contract safely - classify, apply, lint, diff against main, regenerate, record in doc/api/changelog.md
argument-hint: <feature-slug> <description of the change | apply doc/api/proposals/<slug>.md>, e.g. transfer-funds T17 429 problem and rate-limit headers
allowed-tools: Read, Glob, Grep, Write, Edit, Bash
---

# Contract change (API-first)

Input: $ARGUMENTS
- First word: feature slug -> spec `doc/spec/<slug>.md`.
- Rest, one of:
  - `apply doc/api/proposals/<slug>.md`: apply a proposal written and approved in `/api-spec` (a new feature's
    operation on the existing contract). The proposal is the change: its A-decisions, mapping-table rows, YAML
    fragments, named examples and expected classification. Stop if the file does not exist, its Status is not
    `Approved`, its spec is not `Agreed`, or its contract base version differs from the contract's `info.version`
    (then the proposal must be refreshed in `/api-spec`). Never edit the proposal.
  - free-text description of the change. It may name a backlog item (`T17`); then `doc/backlog.md` is part of the
    input.
Contract: `src/main/resources/openapi/fund-transfer-api.yaml` (the single contract named in CLAUDE.md).

You are an **API designer** changing a published contract. You propose and check, I decide. The contract stays the
single source of truth; this command changes it, the generated code follows, tests and production code follow later
(`/atdd`, `/tdd`).

## Ground rules
- Read `CLAUDE.md`, the spec, the proposal (in apply mode), the whole contract (especially `info.description`:
  A-decisions, mapping table, example-key note), `.spectral.yaml`, `doc/backlog.md` and `doc/api/changelog.md`
  (if it exists) first.
- Files this command may change: the contract, `doc/api/changelog.md`, a backlog override in `.spectral.yaml`
  (removal only), and the spec only if I approved the exact edit in Phase 1. Nothing else.
- **Never edit tests or production code**, not even to fix a compile error the change causes. Never edit
  `doc/backlog.md` (an item is removed only when a test covers it; that happens after `/atdd`).
- **Never decide a breaking change.** MAJOR is a versioning decision for a human: stop.
- **Never weaken `.spectral.yaml` to pass**: no new overrides, no lower severities, no disabled rules, no wider
  patterns. Extending the contract-level example-key list (`ft-example-key-traceable` + `info.description`) is a
  ruleset change that needs my approval in Phase 1.
- **The contract validates shape, never business rules** (same rule as `/api-spec`): required fields, types,
  formats, identifier patterns, enums of supported values, technical size limits. A change that encodes a rule
  R1..Rn (e.g. `minimum` on `amount`, a decimal-places limit) is a conflict.
- Errors stay RFC 9457 Problem Details (A16, A18). A new error case or a change to a problem's fields starts here
  with a named example whose key traces to a spec example ID (or an approved contract-level key).
- Temporary files go in a directory outside the repository: create it once with `mktemp -d`, print its path, and use
  that literal path in every later command (shell variables do not survive between commands).
- Add `--ignore-cr-at-eol` to every `git diff`. No commits.

## Phase 1 - Understand and classify (read-only; no files changed)
Report:
1. **Restatement:** the change in one or two sentences, and the backlog item it addresses (if any).
2. **Conflict check:** compare the change with every decision (D...) and rule (R...) of the slug's spec, the
   decisions of other specs that the contract enforces for every operation (e.g. transfer-funds D13 through
   `ft-d13-no-balance-in-responses`), and every contract decision (A...) it touches; quote the IDs (spec IDs are
   unique across specs). If it conflicts (e.g. a balance in a response breaks D13, a business
   rule in the schema breaks the shape-only rule), **stop here** and explain the conflict and what would have to
   change first (spec, A-decision, or the request).
3. **Spec impact:** does the change carry business meaning (a new reason, a changed outcome, a new example)?
   If yes, propose the exact spec edit or new examples (IDs, Given/When/Then). Never edit the spec without approval.
   If no, say why it is shape-only.
4. **Proposed YAML edits:** the exact before/after of every touched block (in apply mode: the proposal's fragments
   verbatim, plus the insertion points; any deviation from the proposal is shown as such and needs my approval),
   including:
   - named examples (keys = spec example IDs, or contract-level keys already listed in `info.description`); a new
     spec example key needs no ruleset change, since IDs continue across specs;
   - the `info.description` update (new or changed A-decision, mapping-table row) when the design changes;
   - the `info.version` bump.
5. **Prediction:**
   - **additive or breaking**, and why, seen from a client that works today (request side: a new required field or
     a tighter constraint can reject a request that passes now; response side: a removed or renamed field, a new
     enum value, a changed type);
   - **version bump:** MAJOR = breaking (**stop**: versioning decision for a human), MINOR = additive,
     PATCH = documentation, or a constraint no currently working client can notice (say which existing constraint
     already enforces it, e.g. a pattern that already caps the length);
   - **generated-code effect**, per generated Java file (or "unchanged"; step 5 stops on any difference not listed
     here): DTO fields added/removed/renamed, constructor arguments (required fields become
     constructor parameters of the generated DTO), validation annotations (`@NotNull`, `@Size`, `@Pattern`,
     `@Min`/`@Max`, `@DecimalMin`, ...), new enum constants, changed API interface signatures, and changed
     description text (Javadoc, `@Schema(description = ...)`) produced by edited `description` fields;
   - in apply mode, compare with the proposal's expected classification; a difference is reported in Phase 1;
   - **runtime effect:** which requests now get 400 `INVALID_REQUEST` (and with which `invalidParams[].name`) that
     did not before, or "none".
6. **Affected tests** (with `file:line`), found by searching `src/test/java`:
   - exact key-set assertions (`containsOnlyKeys`, `containsExactly`, `containsExactlyInAnyOrder`, `isEqualTo` on a
     map or a whole body);
   - strict JSON comparisons (`JSONCompareMode.STRICT`, `strict = true`, full-body string literals);
   - contract ITs (`*ContractIT`), web slice tests (`@WebMvcTest`), acceptance tests that send the touched fields;
   - uses of named-example values that the change touches (grep the values, not only the keys);
   - constructors of generated DTOs (`new <Name>Dto(`) in tests and in the web adapter (these break at compile time
     when a required field is added).
   For each: what will happen (still green / compile error / red assertion) and why.
7. **Spectral:** which rules or overrides the change is expected to affect (e.g. the T16 override can go).
Then list the files Phase 2 will change and ask me to reply `go` (I may edit the proposal or approve a spec edit).

## Phase 2 - Apply and check (after `go`)
1. **Baseline** (before any edit):
   - `mktemp -d` (for the generated sources below).
   - Run `scripts/check-contract.sh` (base: `git merge-base HEAD main`). Record Spectral errors and warnings per
     rule, and every oasdiff ERR/WARN already on the branch: this is "before". If oasdiff already reports findings,
     the branch had already changed the contract against that base (oasdiff then reports both changes together);
     say so.
   - `./mvnw -q generate-sources`, then copy `target/generated-sources/openapi` to `<tmp>/generated-before`.
2. **Edit** the contract exactly as approved (and the spec, only if approved). Bump `info.version`.
   Show `git diff --ignore-cr-at-eol` of the changed files.
3. **Spectral:** run `scripts/check-contract.sh`: 0 Spectral errors required (exit 1 = Spectral errors). Report
   warnings before vs after, per rule.
   If there are errors, fix the contract (never the ruleset) and re-run; if the fix would change the approved
   proposal, stop and ask.
4. **oasdiff:**
   from the same run, its oasdiff sections against the merge base:
   - `breaking` (report every ERR and WARN line and the counts in the summary);
   - `changelog`.
   Compare with the step-1 baseline first: only an ERR or WARN that is **new** (a rule id and property not already
   in the baseline) comes from this change; findings already in the baseline were decided by an earlier entry and
   are reported as "already accepted there". Then compare the new findings with the Phase 1 prediction. **If
   oasdiff reports a new breaking finding (ERR, or a WARN that matches a breaking category) where Phase 1 predicted
   additive or PATCH, STOP.** Explain both views: what oasdiff detected
   (a structural rule) and why Phase 1 judged that no working client can notice it (or that it was wrong).
   I decide; wait for `accept <classification>: <reason>` or `stop`. The reason goes into the changelog verbatim.
   On `stop`, leave the working tree as it is and list the files this run changed.
5. **Regenerate and compile:** `./mvnw -q compile`. Report generator success or the compile errors (first relevant
   lines). Then compare the generated Java sources only, ignoring the generator's checksum and metadata files
   (`.openapi-generator/`):
   `diff -r -x .openapi-generator <tmp>/generated-before target/generated-sources/openapi`.
   Compare every difference with the Phase 1 generated-code effect. **If a generated Java source differs in a way
   Phase 1 did not predict (an unpredicted file, field, constructor parameter, annotation, enum constant or
   signature), or a predicted difference is missing, STOP**, as in step 4: show the unpredicted difference and
   why Phase 1 missed it. I decide; wait for `accept generated: <reason>` or `stop`. The reason goes into the
   changelog verbatim. On `stop`, leave the working tree as it is and list the files this run changed.
   A compile error caused by a new required field (a DTO constructor gained a parameter) is the **expected first
   RED** for `/atdd` and `/tdd` when Phase 1 predicted it: report it, do not fix it.
6. **Changelog:** add an entry at the top of `doc/api/changelog.md` (create it with a `# API changelog` heading
   and a one-line note "Newest first. Written by /contract-change." if missing):
   ```markdown
   ## <new version> - <YYYY-MM-DD>
   - **Change:** <one or two sentences; A-decisions touched>
   - **Classification:** <MAJOR | MINOR | PATCH> - <why>
   - **Prediction:** <Phase 1 classification>; oasdiff: <none | rule ids with levels>; generated code: <effect | unchanged>
   - **oasdiff:** <breaking: none | n ERR, m WARN, with rule ids>; changelog: <summary>
   - **Decision:** <as predicted (classification, oasdiff and generated code all match the Prediction) |
     accepted by the developer: reason verbatim, per stop (oasdiff, generated)>
   - **Backlog:** <Tn addressed; closes when <test> is green | none>
   ```
   In apply mode, the Change line names the proposal file and the A-decisions added.
7. **Backlog override:** if the change makes a backlog item's override in `.spectral.yaml` unnecessary, remove that
   override block (and only that block), re-run `scripts/check-contract.sh` and show the Spectral output: 0 errors, and the item's warnings gone.
   If removing it produces errors, restore the block byte for byte and report that the item is not closed by this
   change.
8. **Hand-over:**
   - the affected tests from Phase 1, updated with what actually happened (`file:line`, still green / compile error /
     expected to go red);
   - the next commands with suggested arguments, e.g. `/atdd <slug> contract` for a new contract-level example,
     `/atdd <slug> R<n>-E<m>` for a new spec example (in apply mode: the spec's rules, one `/atdd <slug> R<n>` per
     rule), `/tdd <example ID>` for the first failure; or "none needed" with the reason (e.g. PATCH with no
     observable behaviour);
   - the backlog row I can remove once the named test is green.
Then stop.

Finish with: files changed, version before -> after, classification, Spectral errors/warnings before -> after,
oasdiff verdict, generated-code verdict (as predicted / accepted / stopped), compile result, and any assumption you
made.
