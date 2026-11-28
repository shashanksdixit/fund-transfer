---
description: ATDD outer loop - derive failing acceptance tests from the agreed spec and the OpenAPI contract
argument-hint: <feature-slug> <example IDs or rule IDs, e.g. R7-E1 | R1 | R2-E3,R2-E5 | contract>
allowed-tools: Read, Glob, Grep, Write, Edit, Bash
---

# ATDD - acceptance tests first (outer loop)

Input: $ARGUMENTS
- First word: feature slug -> spec `doc/spec/<slug>.md`, contract `src/main/resources/openapi/fund-transfer-api.yaml`.
- Rest: which examples to turn into acceptance tests. A rule ID (`R1`) means all its examples.
  `contract` means the contract-level examples (example keys without a spec ID, e.g. `invalid-currency`).
  Spec IDs are unique across specs (CLAUDE.md), so a selected ID must belong to this slug's spec: stop if it is
  defined in another spec.

You write **acceptance tests and test support code only**. You never write production code in this command.
The goal is a test that is RED for the RIGHT REASON. Making it green is the job of `/tdd`.

## Ground rules
- Read `CLAUDE.md`, the spec, the contract and everything under `src/test/java/**/acceptance/` first.
- Stop if the spec is not `Agreed`, or if a selected example does not exist.
- **Black box over real HTTP.** Tests call the running app (`@SpringBootTest(webEnvironment = RANDOM_PORT)`).
- **Assert on the raw JSON on the wire** (JSON path / maps). Never use the generated DTOs from
  `adapter.in.web.generated` in acceptance tests: if the contract and the code drifted together, a DTO-based
  test would not notice.
- **Expected values come from the documents, never from the code:**
  - HTTP status and `code` from the contract's mapping table;
  - `detail` = the exact reason text from the spec's "Rejection reasons" table;
  - balances and outcome fields from the spec example.
- **Every example asserts balances** of the accounts involved after the call (unchanged for rejections).
- Accepted outcomes: assert every field of the outcome. Server-generated identifiers are asserted against the
  format the contract defines for them (its A-decision), never against a fixed value.
  For resubmission examples (the spec's idempotency rule, if it has one), assert the same identifier and
  timestamps as the original response.
- **Given state is built through the API whenever possible**: earlier transfers in a "Given" are made by calling
  the API with the clock set to that moment, then the clock is moved to "now". Only reference data (accounts)
  and the clock are set up outside the API.
- **Layers in the test code:** test classes talk only to drivers; only drivers touch the app.
  Drivers are the only test classes allowed to use production types (e.g. an out-port to seed accounts).
- Naming (CLAUDE.md), all in `src/test/java/com/example/fundtransfer/acceptance/`:
  - spec examples: one test class per feature, `<Feature>AcceptanceIT`, `<Feature>` = the slug in PascalCase
    (`transfer-funds` -> `TransferFundsAcceptanceIT`, `reverse-transfer` -> `ReverseTransferAcceptanceIT`);
    one test method per example, named like `r7_e1_accepted_transfer_returns_full_outcome`, with
    `@DisplayName("R7-E1: ...")`;
  - contract-level examples: in `<GeneratedInterface>ContractIT`, named after the generated API interface the
    example exercises (`TransfersApi` -> `TransfersApiContractIT`); an interface that has none yet gets its own
    class, named the same way. `@DisplayName("CONTRACT invalid-currency: ...")`; a test of a contract decision
    also names its A-ID (CLAUDE.md).
- Never `@Disabled`, never mock production code, never edit production code, the spec or the contract.
- Any change to `pom.xml` needs my explicit approval in this conversation.

## Phase 1 - Analyse (no files changed)
Report:
1. For each selected example: the HTTP request (body as JSON, fields omitted where the example says so),
   expected status, `code`, `detail` (or the full outcome), the clock settings and the Given steps, and the
   balance assertions.
2. Harness status: which of these exist already under `acceptance/support/` and which are missing:
   - acceptance test base (annotation or base class) with RANDOM_PORT and the test configuration;
   - `TestClock`: a mutable `java.time.Clock`, exposed as the `@Primary` `java.time.Clock` bean (production code
     must read time from that bean), reset before each test to the "current date/time" and time zone of the
     reference data of **the spec this test class tests**. The value comes from the test class (e.g. a constant
     per `<Feature>AcceptanceIT`), never from a value hard-wired in the shared harness; if the harness hard-wires
     one, say so and plan the change in Phase 2;
   - `DatabaseCleaner`: schema-agnostic cleanup of all H2 tables before each test (no knowledge of table names);
   - the API driver for the operations under test (existing: `TransferApiDriver`; extend it, or add
     `<Feature>ApiDriver` for operations it does not cover): sends requests with `RestTestClient` (Spring
     Framework 7, spring-test) to the random port; builds the body as a map so that fields can be omitted; returns
     status + JSON body;
   - `AccountsDriver`: seeds the spec's reference accounts and reads balances.
3. Build status: is a Failsafe plugin declared so that `*IT` classes run in `./mvnw verify`?
Then ask me to confirm before Phase 2.

## Phase 2 - Plan (no files changed)
- List the files you will create or change, with one line on each file's responsibility.
- For any missing harness piece, show its public methods.
- For `AccountsDriver`: propose the production out-port(s) and domain type(s) it needs (names, methods,
  package). These do not exist yet; the acceptance test is designing them. Keep them minimal.
- If `pom.xml` must change, show the exact XML and ask for approval.
Wait for me to reply `go`.

## Phase 3 - Write and run
1. Write the test code and harness from the approved plan.
2. Run `./mvnw verify` (or the narrowest command that compiles and runs the selected tests) and capture output.
3. Classify the result:
   - **RIGHT REASON (expected red):** compile errors only for production types/ports that the plan said are
     missing; application context fails only for a missing production bean; 404 because no controller
     implements the generated interface; wrong status/body because behaviour is missing.
   - **WRONG REASON:** typo, test bug, harness bug, wrong expectation. Fix these in test code only and re-run.
   - **GREEN ON ARRIVAL:** the test passes immediately because existing behaviour already covers it.
     Report the reason, then prove the test can fail: temporarily change one expected value, run it, show
     the failure, and restore it. A test that has never failed proves nothing.
4. Stop when every selected test is red for the right reason. Do not write production code.

Finish with: files created/changed, the exact failure for each test (first relevant line), the classification,
unit test and acceptance test counts, and the list of production types/beans the failures are asking for
(this list is the input for `/tdd`).
