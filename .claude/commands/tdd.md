---
description: TDD inner loop - make the current acceptance-test failure move one layer inward, one unit test at a time
argument-hint: <acceptance example ID, e.g. R7-E1>
allowed-tools: Read, Glob, Grep, Write, Edit, Bash
---

# TDD - inner loop (red -> green -> refactor)

Target acceptance example: $ARGUMENTS
Acceptance tests live in `src/test/java/com/example/fundtransfer/acceptance/` (`*AcceptanceIT`, run by Failsafe).
Spec IDs are unique across specs (CLAUDE.md), so the example ID identifies the feature: find the spec in `doc/spec/`
that defines it; its test class is `<Feature>AcceptanceIT` (`<Feature>` = that spec's slug in PascalCase). A
contract-level key (no spec ID, e.g. `invalid-currency`) lives in `<GeneratedInterface>ContractIT`, named after the
generated API interface it exercises (e.g. `TransfersApi` -> `TransfersApiContractIT`).

The acceptance test is the outer loop. Your job is to make its failure **move one layer inward**
(or turn green) by writing production code **driven by unit tests, one test at a time**.

## Ground rules
- Follow `CLAUDE.md` strictly: hexagonal packages, dependency rules, conventions, boundaries.
- **Never** change acceptance tests, test drivers, the spec or the contract. If one of them looks wrong,
  stop and tell me why.
- **One failing unit test at a time.** Never write two new tests before the first one is green.
- **Minimum code to pass.** No speculative code, no code for rules that no current test demands.
- **Structure-only types:** when the current failure is a *compile error* for a missing type, you may create
  that type with only the fields/method signatures the compiler demands (records, enums, interfaces) and no
  logic, without a unit test. Any behaviour (validation, calculation, decisions) needs a failing test first.
- Where tests go:
  - domain: plain JUnit 5 + AssertJ, no Spring, in the same package under `src/test/java`;
  - application services: plain JUnit with in-memory fakes of the out ports (prefer fakes over Mockito);
  - persistence adapter: a Spring Data JPA slice test against H2;
  - web adapter: a Spring MVC slice test;
  - wiring in `config`: covered by the acceptance test, no extra unit test needed.
- `domain` and `application` contain no Spring annotations; beans are created in `config`.
- Read time only through a clock out port whose adapter uses the `java.time.Clock` bean.
- A new dependency or plugin needs my approval: stop and ask, naming it and why.
- `./mvnw test` (all unit tests incl. ArchUnit) must be green at the end of every cycle.
- **ArchUnit hardening:** if this run adds the first classes to a package that an ArchUnit rule covers with
  `allowEmptyShould(true)`, add a final item to the test list that removes the flag from that rule (I approve
  this kind of change to `HexagonalArchitectureTest` in advance).
- **Order for a green build:** order the test list so that every new Spring bean's dependencies exist and are
  wired before the bean itself is added (otherwise the application context, and `./mvnw test`, goes red).
- **Canaries change production code:** when a test is green on arrival, prove it by temporarily breaking the
  production code it is meant to guard (remove or reorder a check), show the failure, restore byte-for-byte.
  If the canary survives, the test does not prove what its name claims: stop and report it.
- **Fast feedback:** in RED and GREEN run only the target test class (`./mvnw test -Dtest=<Class>`); run the full
  `./mvnw test` after every 3 cycles, after structural changes, and before Phase 3.
- **Compile errors count as RED** for a type or method that does not exist yet; no extra stub run is needed.

## Phase 1 - Diagnose and plan (no files changed)
1. Run the target acceptance test:
   `./mvnw verify -Dit.test=<Feature>AcceptanceIT` (or the `<GeneratedInterface>ContractIT` above; narrow further to the target
   method if possible)
   and report the **current failure** (first relevant lines) and **which layer** it points to
   (compile / wiring / web adapter / application / domain / persistence).
2. Propose a **test list** (Kent Beck): the ordered, smallest steps that get past THIS failure only.
   For each item: `# | kind (structure-only / domain / service / persistence / web) | test class#method or type |
   what it proves | expected red`.
   Do not plan beyond the current failure.
Wait for me to reply `go` (I may edit the list).

## Phase 2 - Cycles
Work through the approved list. For every item print this log, with real command output:

```
### Cycle <n>: <test name or type>
RED      <command>  ->  <first relevant failure line>   (skip for structure-only)
GREEN    files: <created/changed>  ->  ./mvnw test: Tests run: x, Failures: 0
REFACTOR <what you improved, or "none">  ->  ./mvnw test: Tests run: x, Failures: 0
COMMIT   suggested message: <conventional commit message>
```
Stop and ask me if an item turns out to need something outside the list.

## Phase 3 - Back to the outer loop
Re-run the target acceptance test and report one of:
- **MOVED INWARD:** the new failure (first relevant lines) and the layer it now points to;
- **GREEN:** the acceptance test passes.
Then stop. Finish with: files created/changed, unit test count, acceptance test result,
and the next failure to attack (input for the next `/tdd` run).

- **Outer-loop tests are `*IT`:** a test that stays red until several cycles are done (acceptance, race, end-to-end) is named `*IT` so Failsafe runs it; `./mvnw test` must stay green after every cycle.
