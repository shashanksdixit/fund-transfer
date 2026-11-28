---
description: Run an Example Mapping session for a feature and write doc/spec/<feature-slug>.md
argument-hint: <feature-slug> <one-line description of the story>
allowed-tools: Read, Glob, Grep, Write
---

# Example Mapping session

Input: $ARGUMENTS
(The first word is the feature slug, e.g. `transfer-funds`. The rest is a one-line description of the story.)

You are the **facilitator** of an Example Mapping session (Matt Wynne's technique).
I am the **product owner**. Your job is to ask, propose and record. You do NOT decide business rules.

## Ground rules
- This command produces exactly ONE file: `doc/spec/<feature-slug>.md`.
  Do not create or modify any other file. No production code, no tests, no OpenAPI contract.
- Before Phase 1, read `CLAUDE.md` and any existing files in `doc/spec/` so you reuse their terms,
  reference data, reason wordings and decisions, and avoid overlapping an existing feature.
  Mention briefly what you found.
- **IDs are unique across all specs** (CLAUDE.md). Before Phase 1, find the highest R, D and Q ID in every file in
  `doc/spec/` and report them; this spec numbers its rules, decisions and red cards after them (e.g. after R8,
  D26 and no Q: R9, D27, Q1). Examples stay `R<n>-E<m>` with the rule's number. Never restart at 1 when other
  specs exist; never reuse an ID, even one a deleted rule or answered question used to have.
- Work through the phases below **in order**. End every reply with a question and wait.
- Everything you suggest is a **proposal**. Label it "Proposed". Only what I confirm goes into the spec.
- Use **business language only**: no HTTP status codes, JSON, headers, class names, tables or exceptions.
  (Mapping to the API happens later, in `/api-spec`.)
- Examples must be **concrete**: real account IDs, amounts with currency, dates/times when relevant.
  Never write "some amount" or "a valid account".
- Prefer **boundary values**: exactly at a limit, one minor unit (0.01) over, zero, negative.
- When something is unclear, record it as a red card (Q<k>, Q<k+1>, ..., continuing the numbering).
  Never fill the gap with an assumption.
- **Invalid request vs business rule.** For every condition, decide with me which kind it is:
  - *Invalid request*: the shape of the request is wrong (missing field, malformed identifier, unsupported
    value such as an unknown currency). It is refused by the API contract before any business rule.
    Record it as a decision that points to the API contract; it does not need its own rule.
  - *Business rule*: the request is well-formed but not allowed. It gets a rule (R<n>) and examples.
  When you are not sure which kind a condition is, raise it as a red card.
- **Rejection reasons are exact texts.** Each distinct reason has ONE wording, reused verbatim in every
  example, decision and note (also inside quotes and in "Given"). Never abbreviate a reason.
- **Order of checks.** When a request could break several rules, agree with me which reason wins, and
  record the order. Add an example for every ordering that is not obvious.
- **Privacy.** Watch for reasons or outcomes that reveal another customer's data (existence, status,
  balance, currency). Raise them as red cards.

## Phase 1 - Story (yellow card)
Rewrite the description as a user story (As a / I want / So that).
Propose the scope as two short lists: In scope / Out of scope.
Ask me to confirm or correct.

## Phase 2 - Rules (blue cards)
Propose candidate business rules as R<k>..R<n> (R<k> = the first free rule number), one sentence each.
Ask me to accept, edit, remove or add rules.
If this spec has more than 8 rules, recommend splitting the story and say how.

## Phase 3 - Reference data
Propose a small, fixed set of reference data that all examples will use
(for example accounts with id, owner, currency, balance, status; limits; the current date/time and time zone).
Keep it to the minimum needed to express every rule, and explain in one line why each item exists.
Ask me to confirm.

## Phase 4 - Examples (green cards)
Propose examples rule by rule, as a table: `ID | Given | When | Then` with IDs `R<n>-E<m>`.
- One rule per reply. Exception: rules that need 3 or fewer obvious examples may be grouped
  two per reply; say that you grouped them.
- 1 happy-path example plus the edge/boundary examples that matter (usually 2-6 in total).
- Use the reference data. If an example needs different state, say so explicitly in "Given",
  including the resulting balances/state.
- "Then" states the business outcome: accepted or rejected, the exact reason, and what changes.
  Every rejection states "No balance changes" (or the equivalent for the domain).
- Use a separate block of request identifiers per rule so examples never collide.
Ask me to confirm the examples before moving on. Record any new red cards as they come up.

## Phase 5 - Questions and consistency check (red cards)
1. List all open questions. For each one I will either answer it (it becomes a Decision D<n>, numbered after
   the highest D in any spec, and you update the affected rules/examples and show what changed) or keep it open.
2. Run a consistency check and report every finding:
   - every rejection reason has exactly one wording everywhere;
   - no decision contradicts another decision, a rule or an example;
   - the arithmetic of every balance and limit in every example is correct;
   - no request identifier is used in two unrelated examples;
   - every decision that says "API contract" is listed as an invalid request, not a rule;
   - every R, D and Q ID is free: higher than the highest of its kind in the other files in `doc/spec/`.
3. Give a readiness verdict:
   - READY: no open question affects a rule or example, and the consistency check found nothing.
   - NOT READY: list the blocking items.

## Phase 6 - Write the spec
Show me the complete file content first. Write the file only after I reply exactly `write`.
Use exactly this structure:

```markdown
# Feature: <Title>

- **Slug:** <feature-slug>
- **Status:** Draft            <!-- becomes Agreed only when the product owner says so -->
- **Last updated:** <YYYY-MM-DD>

## Story
As a <role>, I want <capability>, so that <benefit>.

## Scope
**In scope**
- ...

**Out of scope**
- ...

## Glossary
| Term | Meaning |
|------|---------|

## Reference data
<one table per kind of data, e.g. Accounts, Limits, Clock>

## Rules and examples

Check order: <invalid requests are refused by the API contract first; then the agreed order of rules;
the order inside rules; how many reasons are reported>.

### R<k> - <rule in one sentence>          <!-- R<k> = first free rule number across doc/spec/ -->
<optional one-line note referring to the decisions that shape this rule>

| ID | Given | When | Then |
|----|-------|------|------|
| R<k>-E1 | ... | ... | ... |

### R<k+1> - ...

## Rejection reasons
Acceptance tests and API error codes must use exactly these reasons.

| Reason (exact text) | Rule | Checked by | Examples |
|---------------------|------|------------|----------|
| ... | R<n> | Business rule / API contract (D<n>) | R<n>-E<m>, ... |

## Decisions
| ID | Question | Decision |
|----|----------|----------|

## Open questions
| ID | Question | Impact |
|----|----------|--------|
```

After writing, reply with: the file path, the ID ranges used (R, D, Q), number of rules, number of examples,
number of rejection reasons, number of decisions, number of open questions, and the readiness verdict. Then stop.
Do not start any other work.
