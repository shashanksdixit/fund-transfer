# New use case: commands, stop points and decisions

The flow for adding a feature to the fund-transfer project with the Claude Code commands.
`‹slug›` is the feature slug (e.g. `reverse-transfer`), `R‹k›` the feature's first rule.
R, D and Q IDs continue across all specs in `doc/spec/`, A-IDs after the highest one in the contract; the commands
report the next free ID (e.g. after R8, D26 and no Q, a new spec starts at R9, D27, Q1).

**Edit it:** this file is the single source of the diagram. Edit the `mermaid` block below and check it in the
VS Code Markdown preview (with Mermaid support); it renders on GitHub, and you can paste the block into
https://mermaid.live to edit it visually.

## Legend

| Colour | Meaning |
|---|---|
| Blue | a Claude Code command you type |
| Green | a human step or a reply you give |
| Yellow diamond | a decision at a stop point |
| Grey | the output and the commit |
| Dashed white | notes: what the command stops for and how to decide |

## The flow

```mermaid
---
config:
  flowchart:
    wrappingWidth: 400
---
flowchart TD
    classDef cmd fill:#e8f0fe,stroke:#3367d6,color:#000
    classDef human fill:#e6f4ea,stroke:#188038,color:#000
    classDef decision fill:#fef7e0,stroke:#f9ab00,color:#000
    classDef out fill:#f1f3f4,stroke:#5f6368,color:#000
    classDef note fill:#ffffff,stroke:#9aa0a6,stroke-dasharray:4 3,color:#3c4043

    start(["New use case"]):::human

    S0["0 · Prepare<br/>git switch main · git pull<br/>git switch -c feature/‹slug›"]:::human
    N0["Note 0 · use case in 2–3 sentences · backlog"]:::note

    S1["1 · /example-map ‹slug› ‹one-line story›"]:::cmd
    N1["Note 1 · 7 stops · decide: business, shape vs rule"]:::note
    D1{"Verdict READY?"}:::decision
    W1["Reply: write<br/>→ doc/spec/‹slug›.md (Status: Draft)"]:::out

    S2["2 · Product owner agrees<br/>sets Status: Agreed in the spec<br/>commit: docs(spec) ‹slug› agreed"]:::human

    S3["3 · /api-spec ‹slug›<br/>existing contract → designs a proposal only"]:::cmd
    N3["Note 3 · 3 stops · decide: reuse A-decisions, MINOR"]:::note
    TAG{"Tag of the new operation?"}:::decision
    TAGN["Note TAG · new tag vs same tag: when to commit"]:::note
    W3["Reply: write<br/>→ doc/api/proposals/‹slug›.md<br/>(Status: Approved, contract base version)<br/>commit the proposal"]:::out

    S4["4 · /contract-change ‹slug› apply doc/api/proposals/‹slug›.md"]:::cmd
    N4["Note 4 · phase 1 predicts · phase 2 checks"]:::note
    G4{"Phase 1 OK?<br/>MINOR · no conflict ·<br/>prediction concrete enough to fail"}:::decision
    V4["Versioning decision (outside this flow):<br/>avoid the break (expand-contract) or plan /v2"]:::human
    NV4["Note V4 · MAJOR: see README, When a change is MAJOR"]:::note
    M4{"oasdiff = prediction?"}:::decision
    A4["Reply: accept ‹classification›: ‹reason›<br/>or stop<br/>(a MAJOR change is never accepted here)"]:::human
    C4{"Generated Java = prediction?"}:::decision
    A4b["Reply: accept generated: ‹reason›<br/>or stop"]:::human
    W4["→ contract 1.x.0 + entry in doc/api/changelog.md<br/>./mvnw verify → commit (only if the build is green)"]:::out

    S5["5 · /atdd ‹slug› R‹k›<br/>(R‹k› = the feature's first rule)<br/>(once also: /atdd ‹slug› contract)"]:::cmd
    N5["Note 5 · 3 stops · decide: Given via API, pom.xml"]:::note
    R5{"RED for the right reason?"}:::decision
    CAN["Note CAN · green on arrival → canary"]:::note

    S6["6 · /tdd R‹k›-E1"]:::cmd
    N6["Note 6 · test list → go · RED → GREEN → REFACTOR"]:::note
    R6{"Acceptance test now?"}:::decision
    W6["./mvnw verify → commit<br/>(acceptance tests + production code together)"]:::out
    MORE{"More rules?"}:::decision
    GAP["Contract gap found while implementing?<br/>/contract-change ‹slug› ‹description›<br/>then back to /atdd"]:::cmd

    S7["7 · /review main"]:::cmd
    N7["Note 7 · decide: how to handle each finding"]:::note

    S8["8 · PR and merge<br/>gh pr create --base main --head feature/‹slug› --body-file ../pr-‹slug›.md<br/>gh pr merge --merge · git switch main · git pull"]:::human
    finish(["Feature on main"]):::human

    start --> S0 --> S1
    S0 -.- N0
    S1 -.- N1
    S1 --> D1
    D1 -->|"no: answer questions, fix examples"| S1
    D1 -->|"yes"| W1
    W1 --> S2 --> S3
    S3 -.- N3
    S3 --> TAG
    TAG -.- TAGN
    TAG --> W3
    W3 --> S4
    S4 -.- N4
    S4 --> G4
    G4 -->|"no: prediction too vague"| S4
    G4 -->|"no: conflict or wrong classification"| S3
    G4 -->|"no: MAJOR because of the requirement"| V4
    V4 -.- NV4
    G4 -->|"yes: reply go"| M4
    M4 -->|"no"| A4
    A4 --> C4
    M4 -->|"yes"| C4
    C4 -->|"no"| A4b
    A4b --> W4
    C4 -->|"yes"| W4
    W4 --> S5
    S5 -.- N5
    S5 --> R5
    R5 -->|"wrong reason: fix test code"| S5
    R5 -.- CAN
    R5 -->|"yes"| S6
    S6 -.- N6
    S6 --> R6
    R6 -->|"moved inward"| S6
    R6 -->|"green"| W6
    W6 --> MORE
    MORE -->|"yes: next rule"| S5
    MORE -->|"no"| S7
    S6 -.->|"gap in the contract"| GAP
    GAP -.-> S5
    S7 -.- N7
    S7 -->|"findings handled"| S8
    S8 --> finish
```

Which command designs and which changes the contract: see [README: Which command changes the contract?](../../README.md#which-command-changes-the-contract).

## Notes

| Note | Step | Stops at | Decide |
|---|---|---|---|
| 0 | 0 · Prepare | - | Write the use case in 2–3 sentences, without rules. If `doc/backlog.md` exists, check it for open items that affect this feature. |
| 1 | 1 · `/example-map` | story + scope → rules → reference data → examples → open questions → consistency check + verdict → complete file | business language only · invalid request (shape) vs business rule · concrete boundary examples · every answer becomes a decision D. IDs continue across all specs (e.g. after R8, D26, no Q: R9, D27, Q1). |
| 3 | 3 · `/api-spec` | summary → design decisions (next free A-ID …) + mapping table → proposal | reuse existing A-decisions (A16 errors, id formats) · the contract checks shape only · one status code and code per reason · expected classification: MINOR for a new operation |
| TAG | 3 · tag of the new operation | - | New tag → new generated interface + own controller → build stays green. Same tag → `TransfersApi` gains a method → `TransferController` stops compiling (no default methods) → commit the contract together with the implementation. |
| 4 | 4 · `/contract-change` | Phase 1 = classification, conflict check (e.g. D13 no balance), prediction (oasdiff rules + levels, generated code per file). Phase 2 = Spectral 0 errors · oasdiff against main · compile · changelog entry with Prediction line · hand-over to `/atdd`. | - |
| V4 | 4 · Phase 1 OK? (MAJOR) | - | The requirement itself is breaking, so a refreshed proposal cannot fix it. First try to avoid the break (expand-contract: the new form as a MINOR change, the old form removed only in a planned major version); otherwise humans decide the versioning with the stakeholders (D-decision, `/v2` next to v1, deprecation). See [README: When a change is MAJOR](../../README.md#when-a-change-is-major); no command supports this yet (backlog T23). |
| 5 | 5 · `/atdd` | analysis → plan (reply `go`) → result | Given state built through the API · expected values from spec + contract · harness changes (new driver, clock from this spec) · approve any `pom.xml` change explicitly. RED tests are not committed alone: they are committed with the implementation that makes them green. |
| CAN | 5 · RED for the right reason? | - | green on arrival → canary: change one expected value, see it fail, restore byte-for-byte. |
| 6 | 6 · `/tdd` | diagnosis + test list → reply `go` | Cycles RED → GREEN → REFACTOR · production canaries for green-on-arrival tests · never change a test expectation to get green · Claude never commits. |
| 7 | 7 · `/review` | - | blocker / major → fix before the PR (through `/tdd`). Minor / nit → fix now, backlog row, or PR note. Challenged decisions → discuss, not an automatic change. Update README, `CLAUDE.md` and `doc/backlog.md` for new lessons. |

## Your replies at the stop points

| Reply | Where | Meaning |
|---|---|---|
| `write` | `/example-map`, `/api-spec` | write the file exactly as shown |
| `go` | `/contract-change` (end of phase 1), `/atdd` (plan), `/tdd` (test list) | apply the approved plan |
| `accept ‹classification›: ‹reason›` | `/contract-change` phase 2, oasdiff step | oasdiff reports a new breaking finding where the prediction said additive or PATCH; your reason goes into the changelog verbatim |
| `accept generated: ‹reason›` | `/contract-change` phase 2, compile step | the generated Java differs from the prediction, and you judge it harmless; your reason goes into the changelog verbatim |
| `stop` | the two `/contract-change` phase 2 stops (any other stop point too) | end the run; the working tree stays as it is and the changed files are listed |
| a correction in your own words | any stop point | Claude revises and asks again |

## Who decides what

| Topic | Decided by |
|---|---|
| Rules, examples, scope (business) | the product owner (`/example-map`, `Status: Agreed`) |
| Paths, status codes, A-decisions (API design) | you (`/api-spec`) |
| MAJOR (breaking) changes | always a human: `/contract-change` stops |
| oasdiff or generated Java differs from the prediction | you: `accept …: ‹reason›` or `stop` (`/contract-change` phase 2) |
| Changes to `pom.xml` | you, explicitly (`/atdd` plan, `/tdd` stops and asks) |
| Expected values in tests | the spec and the contract, never the code |
| Commits | you, after a green `./mvnw verify`; Claude never commits |

## Three rules of thumb

1. **Business or shape?** Business goes into the spec (product owner); shape goes into the contract (you).
2. **Can this prediction fail?** Ask for concrete statements: rules, levels, files, lines.
3. **Has this test ever been red?** If not, it proves nothing until a canary was caught.
