# Fund Transfer Service

## 1. What this is

A tutorial and test project. It shows, on one banking use case (transfer funds between two accounts of the
same bank), how to work with Claude Code using:

- **API-first** design: an OpenAPI contract is written before any code, and the web interfaces and DTOs are
  generated from it;
- **ATDD + TDD**: acceptance tests derived from an agreed spec drive the work (outer loop), unit tests written
  one at a time drive the code (inner loop);
- **Hexagonal architecture** (ports and adapters), enforced by ArchUnit tests.

It is **not production software**. Following the process matters more here than delivering features
(see [CLAUDE.md](CLAUDE.md)). Its first feature is `transfer-funds` (`POST /transfers`); the agreed specs are in
[doc/spec/](doc/spec/) and the operations in the contract.

## 2. Tech stack

Versions are taken from [pom.xml](pom.xml) and [.mvn/wrapper/maven-wrapper.properties](.mvn/wrapper/maven-wrapper.properties).

| Item | Version / note |
|------|----------------|
| Java | 25 (`java.version`) |
| Spring Boot (parent) | 4.1.2 |
| Starters | `spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `spring-boot-h2console` |
| Database | H2, in-memory, `runtime` scope (version managed by the Boot parent) |
| Test starters | `spring-boot-starter-webmvc-test`, `spring-boot-starter-data-jpa-test`, `spring-boot-starter-validation-test` (JUnit 5, AssertJ, Mockito come through these) |
| ArchUnit | `archunit-junit5` 1.5.1 |
| OpenAPI generator | `openapi-generator-maven-plugin` 7.24.0, generator `spring`, `interfaceOnly`, model suffix `Dto` |
| Acceptance tests | `maven-failsafe-plugin` (version from the Boot parent), runs `*IT` classes in `verify` |
| Maven | 3.10.0 through the Maven wrapper 3.3.4 — always use `./mvnw` |
| Lombok | not used |

## 3. Quick start

### Prerequisites
- JDK 25 on the `PATH`. Check with `java -version`.
- No Maven install needed: the wrapper downloads Maven 3.10.0.
- Commands below are for Git Bash (the shell this project is developed in). In `cmd`/PowerShell use `mvnw.cmd`.
- For contract changes only (see [Contract governance](#contract-governance-spectral)):
  - **Node.js**, for `node` and `npx`. Spectral is not installed: `npx -y` fetches the Spectral CLI version pinned
    in [scripts/check-contract.sh](scripts/check-contract.sh) (`SPECTRAL_PKG`).
  - The OWASP ruleset that [.spectral.yaml](.spectral.yaml) extends is JavaScript loaded from the network (unpkg)
    at lint time: its version is pinned in the URL, but there is no integrity check, and linting needs network access.
  - **oasdiff**, as a native binary (no Docker), in the version the script is tested with (`OASDIFF_TESTED` in
    [scripts/check-contract.sh](scripts/check-contract.sh); another version only prints a warning). The commands
    below install v1.40.0; if `OASDIFF_TESTED` names another version, use that tag.

    Windows (Git Bash), with the GitHub CLI `gh`; `~/bin` must be on the `PATH` (check with `which oasdiff`):

    ```bash
    mkdir -p ~/bin && cd ~/bin
    gh release download v1.40.0 -R oasdiff/oasdiff -p '*_windows_amd64.tar.gz' -p checksums.txt
    sha256sum -c --ignore-missing checksums.txt     # must print "oasdiff_1.40.0_windows_amd64.tar.gz: OK"
    tar -xzf oasdiff_1.40.0_windows_amd64.tar.gz     # oasdiff.exe and LICENSE
    oasdiff --version                                # oasdiff version 1.40.0
    ```

    macOS: `brew install oasdiff` installs the latest release; check `oasdiff --version` against `OASDIFF_TESTED`.

### Build and test

```bash
./mvnw compile        # regenerates TransfersApi and the *Dto classes from the contract, then compiles
./mvnw test           # unit tests only (Surefire): domain, application, adapters, ArchUnit
./mvnw verify         # unit tests + all *IT classes (Failsafe): acceptance, contract and race tests

./mvnw test -Dtest=MoneyTest                                  # a single unit test class
./mvnw verify -Dit.test=TransferFundsAcceptanceIT             # a single IT class (unit tests run first)
./mvnw verify "-Dit.test=TransferFundsAcceptanceIT#r7_e1_accepted_transfer_returns_full_outcome"   # one IT method
```

`-Dit.test=TransferFundsAcceptanceIT` is the form `/tdd` uses. Generated sources go to
`target/generated-sources`; they are never edited and never committed.

### Check the contract

```bash
scripts/check-contract.sh              # Spectral, then oasdiff against git merge-base HEAD main
scripts/check-contract.sh <git-ref>    # oasdiff against another base
scripts/check-contract.sh --strict     # an oasdiff ERR is fatal too
```

Exit codes: 0 = Spectral clean (oasdiff findings reported), 1 = Spectral errors, 2 = `--strict` and an oasdiff
ERR, 3 = usage or environment problem (missing `node`/`npx`/`oasdiff`, unknown base ref). Spectral and oasdiff
findings are counted from their JSON reports. The summary also lists Spectral findings per rule, base -> working
tree (when the base has a `.spectral.yaml`).

The script lints the repository file, not a copy (the overrides in `.spectral.yaml` match the repository path), and
diffs against a temporary copy of the base outside the repository. Spectral must report 0 errors; its warnings are
the open debt items from `.spectral.yaml`. A breaking finding that was accepted with a recorded reason
([doc/api/changelog.md](doc/api/changelog.md)) is reported on every run until the branch is merged, so it is not
fatal by default; `--strict` makes it exit 2.

### Run the app

```bash
./mvnw spring-boot:run      # listens on http://localhost:8080
```

The contract example `R7-E1` (request `R7-E1-Request` in
[fund-transfer-api.yaml](src/main/resources/openapi/fund-transfer-api.yaml)):

```bash
curl -i -X POST http://localhost:8080/transfers \
  -H "Content-Type: application/json" \
  -d '{"requestId":"REQ-0061","sourceAccountId":"ACC-1001","destinationAccountId":"ACC-2001","amount":"1234.56","currency":"INR"}'
```

**What the app needs for this to succeed:** the accounts `ACC-1001` and `ACC-2001` must exist, be active, use
INR, and `ACC-1001` must have enough balance and daily limit (the spec's reference data). **When the app runs
on its own, the database is empty**: there is no seed data (no `data.sql`, no startup loader), no endpoint to
create accounts, and the H2 console is not enabled (`/h2-console` answers 404). H2 is in-memory, so everything
is lost on restart. Run as above, the request therefore returns:

```
HTTP/1.1 422
Content-Type: application/problem+json

{"type":"https://example.com/problems/source-account-not-found","title":"Source account not found","status":422,
 "detail":"the source account does not exist","code":"SOURCE_ACCOUNT_NOT_FOUND","instance":"/transfers"}
```

The reference accounts exist only inside the acceptance tests, seeded by
[AccountsDriver](src/test/java/com/example/fundtransfer/acceptance/support/AccountsDriver.java) through the
`AccountRepository` port. To see a `201`, run the acceptance test for `R7-E1` (command above). Contract-level
examples that need no data, such as `invalid-currency` (`"currency":"EUR"`), do work against the running app
and return `400 INVALID_REQUEST` with `invalidParams` naming `currency`.

## 4. Architecture

### Packages (base `com.example.fundtransfer`)

```
src/main/java/com/example/fundtransfer/
├── FundTransferApplication.java
├── domain/                     Account, Money, Transfer, TransferAmount, BusinessDay, ... and domain exceptions
├── application/
│   ├── port/in/                TransferFundsUseCase, TransferFundsCommand, TransferResult   (driving port)
│   ├── port/out/               AccountRepository, TransferRepository, TimeSource, TransferIdGenerator,
│   │                           DuplicateRequestIdException                                   (driven ports)
│   └── service/                TransferFundsService
├── adapter/
│   ├── in/web/                 TransferController (implements generated TransfersApi), ProblemTypes,
│   │                           ContractViolationHandler, TransferRejectionHandler, UnexpectedErrorHandler
│   ├── in/web/generated/       generated into target/generated-sources (api/TransfersApi, model/*Dto) - never edit
│   ├── out/persistence/        *JpaEntity, SpringData*Repository, Account/TransferPersistenceAdapter
│   └── out/system/             ClockTimeSource, UuidTransferIdGenerator
└── config/                     TransferConfiguration, PersistenceConfiguration,
                                TransactionalTransferFundsUseCase, RetryingTransferFundsUseCase

src/test/java/com/example/fundtransfer/
├── acceptance/                 <Feature>AcceptanceIT (e.g. TransferFundsAcceptanceIT),
│                               <GeneratedInterface>ContractIT (e.g. TransfersApiContractIT)
│   └── support/                AcceptanceTestBase, drivers, TestClock, FaultInjectingTransferRepository, ...
├── architecture/               HexagonalArchitectureTest (ArchUnit)
├── domain/                     plain JUnit tests
├── application/port/out/       *RepositoryContract, InMemory*Repository fakes and their tests
├── application/service/        TransferFundsServiceTest (uses the fakes)
├── adapter/in/web/             TransferControllerTest (MVC slice)
├── adapter/out/persistence/    *PersistenceAdapterTest (inherit the port contracts, run against H2)
├── adapter/out/system/         ClockTimeSourceTest, UuidTransferIdGeneratorTest
├── config/                     decorator tests, ConcurrentTransfersIT, ConcurrentIdenticalRequestsIT
└── support/                    DatabaseCleaner
```

### Dependency rules
From [CLAUDE.md](CLAUDE.md#architecture-hexagonal---base-package-comexamplefundtransfer):
- `domain` depends on nothing outside the JDK (no Spring, `jakarta.*` or JPA).
- `application` depends only on `domain`; no Spring annotations. Beans are created in `config`.
- Adapters depend on `application` and `domain`, never on each other.
- Generated DTOs never leave `adapter/in/web`; JPA entities never leave `adapter/out/persistence`.
- Domain objects are not JPA entities; the persistence adapter maps between them.

### How ArchUnit enforces them
[HexagonalArchitectureTest](src/test/java/com/example/fundtransfer/architecture/HexagonalArchitectureTest.java)
analyses the production classes and runs as a normal unit test in `./mvnw test`, so a broken rule breaks the
build. Its rules:

| Rule | Checks |
|------|--------|
| `domain_depends_only_on_jdk` | `domain..` only uses `java..` and `domain..` |
| `application_depends_only_on_domain_and_jdk` | `application..` only uses `java..`, `domain..`, `application..` |
| `adapters_do_not_depend_on_each_other` | slices `adapter.(*).(*)..` do not depend on each other |
| `generated_api_only_used_by_web_adapter` | `..adapter.in.web.generated..` is only accessed from `..adapter.in.web..` |
| `jpa_entities_only_in_persistence_adapter` | `@jakarta.persistence.Entity` classes live in `..adapter.out.persistence..` |
| `no_cycles_between_top_level_packages` | no cycles between top-level packages |

Because `domain` and `application` may only use `java..` (plus inner packages), Spring, Jakarta and JPA
are blocked there directly. What ArchUnit does not check: it checks where JPA entities live, not that the
adapter never hands them out; and whether a concept sits in the layer that owns it is a `/review` checklist
item (C), not a test.

### The hexagon

```mermaid
flowchart LR
    client(["HTTP client"])

    subgraph web["adapter/in/web"]
        ctrl["TransferController<br/>implements generated TransfersApi"]
        adv["ContractViolationHandler / TransferRejectionHandler<br/>UnexpectedErrorHandler (Problem Details)"]
    end

    subgraph app["application"]
        pin[["port/in<br/>TransferFundsUseCase"]]
        svc["service<br/>TransferFundsService"]
        pout[["port/out<br/>AccountRepository, TransferRepository,<br/>TimeSource, TransferIdGenerator"]]
    end

    subgraph dom["domain"]
        d["Account, Money, Transfer,<br/>TransferAmount, BusinessDay,<br/>domain exceptions"]
    end

    subgraph persistence["adapter/out/persistence"]
        jpa["Account/TransferPersistenceAdapter<br/>JPA entities + Spring Data -> H2"]
    end

    subgraph system["adapter/out/system"]
        sys["ClockTimeSource (java.time.Clock)<br/>UuidTransferIdGenerator"]
    end

    subgraph cfg["config (composition root)"]
        wiring["TransferConfiguration, PersistenceConfiguration<br/>Retrying -> Transactional -> TransferFundsService"]
    end

    client --> ctrl
    ctrl --> pin
    pin -.->|"implemented by"| svc
    svc --> d
    svc --> pout
    jpa -.->|"implements"| pout
    sys -.->|"implements"| pout
    wiring -.->|"creates beans"| svc
    wiring -.->|"imports"| jpa
    wiring -.->|"creates beans"| sys
```

`config` is the only place that knows every part: it wraps the plain service in
`TransactionalTransferFundsUseCase` (transaction boundary) and `RetryingTransferFundsUseCase` (retry on an
optimistic-locking failure or a duplicate request id), and exposes that as the single `TransferFundsUseCase` bean.

## 5. Development process

### Order of work (API-first)

1. **Spec** — example mapping produces `doc/spec/<feature>.md`: rules (R1, R2, ...), examples (R1-E1, ...),
   rejection reasons, decisions (D1, ...), open questions. Humans agree it (`Status: Agreed`). R, D and Q IDs are
   **unique across all specs**: a new spec continues after the highest existing ID (e.g. after R8, D26 and no Q:
   R9, D27, Q1), so example keys, test names and `/tdd` arguments identify their feature without a prefix.
2. **Contract** — `src/main/resources/openapi/fund-transfer-api.yaml`, with design decisions (A1, ...), a
   mapping table (reason → HTTP status → `code`) and named examples whose keys are spec example IDs. The first
   feature writes it (`/api-spec`); every later feature adds to it through a proposal
   (`doc/api/proposals/<slug>.md`, written by `/api-spec`, applied by `/contract-change`).
3. **Generate** — `./mvnw compile` generates `TransfersApi` and the `*Dto` classes.
4. **Acceptance tests** — red for the right reason.
5. **TDD** — unit tests one at a time until the acceptance test is green.

The contract checks **shape only** (required fields, types, patterns, enums of supported values). Business
rules are enforced by the domain so they are reported with their exact reason text
([api-spec.md](.claude/commands/api-spec.md)). Errors use RFC 9457 Problem Details (`application/problem+json`).

### Contract governance (Spectral)

[.spectral.yaml](.spectral.yaml) extends `spectral:oas` (recommended) and the OWASP API Security 2023 ruleset
(`@stoplight/spectral-owasp-ruleset`, version pinned in its URL), and adds project rules, all `error`, for example:

| Rule | Decision | Checks |
|------|----------|--------|
| `ft-d13-no-balance-in-responses` | D13 | no response schema property name contains `balance`, at any depth |
| `ft-a16-error-is-problem-json` | A16, A18 | every inline 4xx/5xx response is `application/problem+json` referencing `#/components/schemas/Problem` |
| `ft-a16-problem-type-uri` | A16 | every problem example's `type` is `https://example.com/problems/<kebab-code>` |
| `ft-example-key-traceable` | example keys | every `components.examples` key is a spec example ID (`Rn-Em`) or a listed contract-level example, plus `-Request`, `-Outcome` or `-Problem` |

Override policy (`overrides:`, each block names its reason):
- **Permanent exceptions** are `off` with the reason: OWASP API4 limits on server-produced response schemas
  (`TransferOutcome`, `Problem`, `InvalidParam`), and the deliberately invalid examples `R8-E2-Request` and
  `invalid-currency-Request`.
- **Temporary debt** is `warn` with its backlog item, so it stays visible in every lint run, and the block is
  removed when the item closes (e.g. T18's override was removed in 1.0.1). `.spectral.yaml` names the open ones.

Every contract edit must lint with 0 errors ([CLAUDE.md](CLAUDE.md#api-first-rules)); a failing rule is fixed in the
contract, never by weakening the ruleset.

### Contract versioning

`info.version` follows the rules in [contract-change.md](.claude/commands/contract-change.md), judged from a client
that works today:
- **MAJOR** — breaking: on the request side a new required field or a tighter constraint that can reject a request
  that passes now; on the response side a removed or renamed field, a new enum value, a changed type. A versioning
  decision for a human: `/contract-change` stops.
- **MINOR** — additive.
- **PATCH** — documentation, or a constraint no currently working client can notice; the existing constraint that
  already enforces it must be named (e.g. a pattern that already caps the length).

[doc/api/changelog.md](doc/api/changelog.md) is the contract's history, newest first, one entry per version
(change, classification, Phase 1 prediction, oasdiff result, decision, backlog). Written by `/contract-change`.

### Outer loop (ATDD) and inner loop (TDD)

- **Acceptance tests** (`src/test/java/com/example/fundtransfer/acceptance/`) call the real app over HTTP
  (`@SpringBootTest(webEnvironment = RANDOM_PORT)`, H2), assert on raw JSON (never on generated DTOs), and take
  expected values from the spec and contract, never from the code. Each method references its example ID, e.g.
  `@DisplayName("R7-E1: ...")`; a test of a contract decision references its A-ID, plus the example key if one
  exists (`"A9, A14 / CONTRACT over-long-amount: ..."`). Spec examples live in `<Feature>AcceptanceIT` (the slug in
  PascalCase: `TransferFundsAcceptanceIT`), contract-level examples in `<GeneratedInterface>ContractIT`, named
  after the generated API interface they exercise (`TransfersApi` → `TransfersApiContractIT`). Before each test
  `AcceptanceTestBase` empties the database (`DatabaseCleaner`) and resets `TestClock` (the `@Primary`
  `java.time.Clock`) to the current time of the spec the class tests; the value comes from the test class, never
  from the shared harness (known gaps are in [doc/backlog.md](doc/backlog.md)).
- **Unit tests**, strictly one at a time: write one failing test → run it and show the failure → minimum code →
  run tests → refactor. Domain tests are plain JUnit; service tests use in-memory fakes; the persistence
  adapter uses a JPA slice on H2; the web adapter a Spring MVC slice.
- An acceptance test turns green only when all its inner-loop work is done. A test must fail for the right
  reason (missing behaviour), not because of a typo. Red acceptance tests are not committed alone: they are
  committed together with the implementation that makes them green.

```mermaid
flowchart TD
    spec["Spec agreed<br/>doc/spec/{feature}.md"] --> contract["Contract<br/>fund-transfer-api.yaml"]
    contract --> gen["./mvnw compile<br/>generate TransfersApi + DTOs"]
    gen --> at["/atdd: write acceptance test(s)"]
    at --> red{"Red for the<br/>right reason?"}
    red -->|"wrong reason"| fixtest["fix test code only"] --> red
    red -->|"green on arrival"| canaryA["canary: change one expected value,<br/>see it fail, restore"] --> next
    red -->|"yes"| tdd["/tdd: test list"]
    subgraph inner["Inner loop - one unit test at a time"]
        u1["RED: one failing unit test"] --> u2["GREEN: minimum code"] --> u3["REFACTOR<br/>./mvnw test green"] --> u1
    end
    tdd --> u1
    u3 --> check{"Acceptance test?"}
    check -->|"moved inward"| tdd
    check -->|"green"| next["next example / rule"]
    next --> at
```

### Canaries (green on arrival)

A test that has never failed proves nothing. When a test passes immediately:
- in `/atdd` (test code only): temporarily change **one expected value**, run it, show the failure, restore
  ([atdd.md](.claude/commands/atdd.md));
- in `/tdd`: temporarily **break the production code** the test guards (remove or reorder a check), show the
  failure, restore byte-for-byte. If the canary survives, the test does not prove what its name claims; stop
  and report ([tdd.md](.claude/commands/tdd.md)).

### Port contract tests and fakes

Each driven port has an abstract contract test in `application/port/out` (`AccountRepositoryContract`,
`TransferRepositoryContract`). Two classes inherit it:
- `InMemory*RepositoryTest` — runs the contract against the in-memory fake used by `TransferFundsServiceTest`;
- `*PersistenceAdapterTest` — runs the same contract against the JPA adapter on H2, **without** a test
  transaction, so every call commits and reads really hit H2.

So the fake and the real adapter are held to the same behaviour, and service tests can use the fake instead
of Mockito.

## 6. Claude Code commands

The commands are in [.claude/commands/](.claude/commands/). Type them in Claude Code as `/<name> <arguments>`.
Everything after the command name is passed as `$ARGUMENTS`; the command file decides how it is read.
Commands that "wait" end their reply and do nothing until you answer.

### Which command changes the contract?

| Situation | Who designs | Who changes the YAML | Typical version step |
|-----------|-------------|----------------------|----------------------|
| The first feature (no contract yet) | `/api-spec` | `/api-spec` writes the contract | `1.0.0` |
| A new use case | `/api-spec` → `doc/api/proposals/<slug>.md` | `/contract-change <slug> apply doc/api/proposals/<slug>.md` | MINOR |
| A change to what exists (a constraint, a guarantee, an example) | `/contract-change`, phase 1 | `/contract-change <slug> <description>` | usually PATCH |
| A gap found while implementing | `/contract-change`, phase 1 | `/contract-change <slug> <description>` | depends on the change |

`/api-spec` designs a new use case's API from its agreed spec (paths, tag, status codes, A-decisions, examples);
`/contract-change` is the only command that changes an existing contract, and every change it applies passes its
checks (lint, oasdiff, version, generated code, changelog). A small change needs no new spec work (phase 1 still
checks its spec impact and proposes any spec edit for your approval), so `/contract-change` handles it alone.

### When a change is MAJOR

A requirement that can only be met by breaking a client that works today (see
[Contract versioning](#contract-versioning)) is not a contract edit but a versioning decision.

**Step 1 — avoid the break if you can (expand-contract).** Add the new form first as a MINOR change, let clients
move to it, and remove the old form only in a planned major version:
- a new request field becomes optional with a documented default, instead of required;
- a renamed or reshaped field is added next to the old one, which is marked `deprecated: true` and still filled;
- a different behaviour gets a new operation, and the old operation keeps its behaviour.

| Requirement | Breaking way | Non-breaking way |
|-------------|--------------|------------------|
| Every transfer records its `channel` | new **required** request field `channel` | optional `channel`, documented default (e.g. `UNKNOWN`) when absent |
| Rename `destinationAccountId` to `targetAccountId` | rename the request field | add `targetAccountId`, make `destinationAccountId` optional and `deprecated: true`; a request carries exactly one of the two |
| Transfers can be scheduled for a later date | change what `POST /transfers` does | a new operation (e.g. `POST /scheduled-transfers`); `POST /transfers` stays immediate |

**Step 2 — if the break is needed: a versioning decision.** Humans decide it with the stakeholders (the clients'
owners), not a command:
- **Decision in the spec:** a D-decision (next free D-ID) that says why the break is needed and how long the old
  version keeps running.
- **Major version in the path:** `/v2/...` next to the current paths, so v1 and v2 run side by side.
- **v2 is a new inbound adapter on the same use case:** a new generated interface (its own tag) and its own
  controller that map v2 DTOs to the same command and result; the application and domain do not know the versions.
- **Deprecation of v1:** `deprecated: true` on the v1 operations, `Deprecation` and `Sunset` response headers, a
  published timeline, and v1 usage measured before v1 is removed.
- **v1 acceptance tests stay green** for the whole transition; v2 gets its own acceptance and contract tests.
- **Changelog:** an entry for the new major version in [doc/api/changelog.md](doc/api/changelog.md).

**The tooling does not support this yet.** `/contract-change` stops at MAJOR and has no path to continue, and
whether v1 and v2 live in one contract file or two is open (backlog T23). Decide that at the first real MAJOR
requirement, then extend the commands.

### `/example-map` — write a feature spec

File: [example-map.md](.claude/commands/example-map.md). Tools: Read, Glob, Grep, Write.

- **Arguments:** `<feature-slug> <one-line description of the story>`. The first word is the slug, the rest is
  the description.
- **Role:** Claude facilitates, you are the product owner. Everything Claude suggests is labelled "Proposed";
  only what you confirm goes into the spec. Business language only (no HTTP, JSON, classes).
- **Phases** — every reply ends with a question and waits:
  1. Story (As a / I want / So that) and scope → you confirm or correct.
  2. Rules, numbered after the highest R in `doc/spec/` (decisions and red cards likewise continue the D and Q
     numbering) → you accept, edit, remove or add (more than 8 rules → Claude suggests a split).
  3. Reference data (accounts, limits, clock) → you confirm.
  4. Examples per rule (`ID | Given | When | Then`) → you confirm, one rule (or two small ones) per reply.
  5. Open questions (you answer → Decision Dn, or keep open), consistency check, verdict READY / NOT READY.
  6. Shows the complete file → **writes only after you reply exactly `write`**.
- **Writes:** exactly one file, `doc/spec/<feature-slug>.md`, with `Status: Draft`. It becomes `Agreed` only
  when the product owner says so. Never code, tests or the contract.

```text
/example-map transfer-funds A customer moves money between two of the bank's accounts
```

### `/api-spec` — write the OpenAPI contract

File: [api-spec.md](.claude/commands/api-spec.md). Tools: Read, Glob, Grep, Write, Edit.

- **Arguments:** `<feature-slug>` → reads `doc/spec/<slug>.md`.
- **Stops immediately** if the spec's Status is not `Agreed` or it has open questions.
- **Phases:**
  1. Summary: rules, examples, rejection reasons, what the spec defers to the contract; whether the contract
     exists (then its version, highest A-ID and the decisions that apply unchanged) → you confirm.
  2. Design decisions table (A-IDs continuing the contract's numbering, A1 for a new contract) and the reason →
     status → `code` mapping; no YAML yet → you accept or change each decision.
  3. Shows the complete content → **writes only after you reply exactly `write`**. Then reports counts and spec
     examples without a contract example, and stops.
- **Writes**, depending on whether the contract exists:
  - **new contract:** `src/main/resources/openapi/fund-transfer-api.yaml` (OpenAPI 3.0.3, version `1.0.0`). The
    command has no shell, so it tells you to run `scripts/check-contract.sh`;
  - **existing contract:** only `doc/api/proposals/<slug>.md` (A-decisions, mapping-table rows, YAML fragments per
    insertion point, named examples, expected classification). It **never edits an existing contract**; the next
    step is `/contract-change <slug> apply doc/api/proposals/<slug>.md`.

  Never Java code, tests, `pom.xml` or the spec, and it does not run code generation.

```text
/api-spec transfer-funds        # first feature: wrote the contract, 1.0.0
/api-spec reverse-transfer      # existing contract: writes doc/api/proposals/reverse-transfer.md
```

### `/contract-change` — change the published contract

File: [contract-change.md](.claude/commands/contract-change.md). Tools: Read, Glob, Grep, Write, Edit, Bash.

- **Arguments:** `<feature-slug> <description of the change>` or `<feature-slug> apply doc/api/proposals/<slug>.md`.
  The first word is the slug (spec `doc/spec/<slug>.md`). The rest is either free text, which may name a backlog
  item (`T18`) and so makes `doc/backlog.md` part of the input, or `apply <proposal>`: the approved `/api-spec`
  proposal is the change (stops if it is not `Approved` or its base version is not the contract's version).
- **Role:** Claude is the API designer and proposes; you decide. The contract changes first, generated code
  follows, tests and production code come later with `/atdd` and `/tdd`.
- **Phases:**
  1. Understand and classify (read-only): restatement, conflict check against the spec's D/R and the contract's A
     decisions (**stops** on a conflict, e.g. a business rule in the schema), spec impact, the exact before/after
     YAML incl. `info.version`, the prediction (additive or breaking, version bump, generated-code and runtime
     effect), affected tests with `file:line`, expected Spectral effect. **MAJOR stops here.** Otherwise
     → **you reply `go`** (you may edit the proposal or approve an exact spec edit).
  2. Apply and check: baseline (`scripts/check-contract.sh` against `git merge-base HEAD main`: Spectral and
     oasdiff before; generated sources before), edit, `scripts/check-contract.sh` again (Spectral with 0 errors,
     oasdiff breaking and changelog). Only findings that are new compared with the baseline come from this change.
     **If oasdiff reports a new breaking finding where Phase 1 predicted additive or PATCH, it stops** and explains
     both views → **you reply `accept <classification>: <reason>`** (the reason goes into the changelog verbatim) or
     `stop`. Then `./mvnw -q compile` and a diff of the generated Java sources (the generator's
     `.openapi-generator/` checksum is ignored). **If a generated source differs from the Phase 1 prediction, it
     stops** in the same way → `accept generated: <reason>` or `stop`. Then the changelog entry (with a
     **Prediction** line next to the classification, so "as predicted" can be checked), removal of a backlog
     override made unnecessary, and the hand-over: affected tests, next `/atdd` / `/tdd` commands (or "none
     needed" with the reason), the backlog row to remove once its test is green.
- **Writes:** the contract, `doc/api/changelog.md`, the removal of a backlog override in `.spectral.yaml`, and the
  spec only for an edit you approved. **Never** tests or production code (a compile error from a new required field
  is the expected first RED for `/atdd` / `/tdd`), `doc/backlog.md`, a MAJOR decision, a weaker `.spectral.yaml`
  (no new overrides, lower severities or wider patterns), business rules in the contract, or a commit.

```text
/contract-change transfer-funds T18 maxLength on AccountId and RequestId
```
1.0.1: predicted PATCH (the patterns already cap the length); oasdiff reported 2 ERR
`request-property-max-length-set`, so it stopped, and the developer replied
`accept PATCH: the existing patterns already cap the length at the same value ...`. T18 closed later with the
contract tests in commit `cf1dab2`.

```text
/contract-change transfer-funds T19 A14: each request field at most once in invalidParams
```
1.0.2: PATCH as predicted, new contract-level example `over-long-amount-Problem` (extending
`ft-example-key-traceable` was approved in Phase 1). The guarantee is new behaviour, so the hand-over leads to
`/atdd` and `/tdd` (see [section 7](#changing-the-published-contract)).

```text
/contract-change transfer-funds over-long-amount-Problem example shows the reason the API returns
```
1.0.3: documentation only (one example value), PATCH as predicted, generated code unchanged; no follow-up commands.

```text
/contract-change transfer-funds new required request field channel
```
Hypothetical: a new required request field is breaking, so Phase 1 classifies it MAJOR and stops; no file changes.

```text
/contract-change reverse-transfer apply doc/api/proposals/reverse-transfer.md
```
How a second feature reaches the contract: the proposal's fragments, A-decisions and examples are applied, linted
and diffed; a new operation is MINOR.

### `/atdd` — acceptance tests first (outer loop)

File: [atdd.md](.claude/commands/atdd.md). Tools: Read, Glob, Grep, Write, Edit, Bash.

- **Arguments:** `<feature-slug> <selection>`. The selection, as defined in the file:
  - one example ID: `R7-E1`
  - a rule ID, meaning all its examples: `R1`
  - a list of examples: `R2-E3,R2-E5`
  - `contract`: the contract-level examples (example keys without a spec ID, e.g. `invalid-currency`,
    `malformed-json`, `internal-error`).
- **Stops** if the spec is not `Agreed` or a selected example does not exist.
- **Phases:**
  1. Analyse: request, expected status/`code`/`detail`, clock and Given steps, balance checks per example;
     which harness pieces exist; whether Failsafe is configured → you confirm.
  2. Plan: files to create/change, public methods of missing harness pieces, the production ports/types the
     tests will ask for; exact XML if `pom.xml` must change (needs your approval) → **you reply `go`**.
  3. Write tests, run them, classify each as RIGHT REASON / WRONG REASON (fixed in test code and re-run) /
     GREEN ON ARRIVAL (canary). Stops when every selected test is red for the right reason.
- **Test classes:** spec examples go into `<Feature>AcceptanceIT` (slug in PascalCase), contract-level examples
  into `<GeneratedInterface>ContractIT` (`TransfersApi` → `TransfersApiContractIT`). `TestClock` is reset to the
  current time of the spec the class tests.
- **Writes:** acceptance tests and test support code only. Never production code, the spec or the contract;
  never `@Disabled`. The final report lists the production types/beans the failures ask for — the input for
  `/tdd`. The red tests are committed later, together with the implementation `/tdd` writes.

```text
/atdd transfer-funds R7-E1
/atdd transfer-funds R1
/atdd transfer-funds R2-E3,R2-E5
/atdd transfer-funds contract
```

### `/tdd` — inner loop (red → green → refactor)

File: [tdd.md](.claude/commands/tdd.md). Tools: Read, Glob, Grep, Write, Edit, Bash.

- **Arguments:** one acceptance example ID, e.g. `R7-E1` (inserted as "Target acceptance example").
  There is no other built-in mode. Anything else you type is free-text context that Claude reads as the target,
  for example backlog items: `/tdd transfer-funds T1 T7 T10` was used here to work on backlog items T1, T7 and
  T10 (commit `91228ea`). Claude interprets such text; the command file gives it no special meaning.
- **Phases:**
  1. Diagnose and plan: finds the spec that defines the example ID (IDs are unique across specs) and runs
     `./mvnw verify -Dit.test=<Feature>AcceptanceIT` (or the `<GeneratedInterface>ContractIT` for a contract-level key; narrowed
     if possible), reports
     the current failure and the layer it points to, proposes a test list for **this failure only**
     → **you reply `go`** (you may edit the list first).
  2. Cycles, one per list item, each logged as RED / GREEN / REFACTOR / suggested COMMIT message with real
     command output. Stops and asks if an item needs something outside the list.
  3. Re-runs the acceptance test and reports **MOVED INWARD** (new failure, next `/tdd` input) or **GREEN**, then
     stops.
- **Rules worth knowing:** one failing unit test at a time; minimum code; types with no logic may be created
  without a test when a compile error demands them; `./mvnw test` green after every cycle; green-on-arrival
  tests get a production-code canary; may remove `allowEmptyShould(true)` from ArchUnit rules (pre-approved).
- **Writes:** production code and unit tests. Never acceptance tests, test drivers, the spec or the contract.
  New dependencies need your approval. It does not commit (it only suggests messages).

```text
/tdd R7-E1
/tdd R6-E2
/tdd transfer-funds T1 T7 T10      # free-text context, not a built-in mode
```

### `/review` — read-only code review

File: [review.md](.claude/commands/review.md). Tools: Read, Glob, Grep, Bash.

- **Arguments:** `[base branch or commit]`, default `main`. Claude reviews
  `git diff <base>...HEAD` plus uncommitted changes (with `--ignore-cr-at-eol`, so line-ending-only changes are
  not findings). If the argument is `all`, there is no diff: every tracked file is reviewed (skipping the Maven
  wrapper and `target/`).
- **No stop points:** it runs in one pass. It reads CLAUDE.md, the specs, the contract and the backlog, goes
  through checklist A–G (spec, contract, architecture, TDD, conventions, security/privacy, build health; A
  includes a BLOCKER check that new spec IDs do not collide with IDs on `main`), runs
  `./mvnw verify` once, and reports: verdict (`APPROVE` / `APPROVE WITH COMMENTS` / `CHANGES REQUESTED`),
  summary, findings table (BLOCKER/MAJOR/MINOR/NIT with file:line and source), backlog impact, what is good.
- **Writes:** nothing. It does not create, modify or delete files, does not commit and does not fix findings.
  Proposed backlog rows are only shown.

```text
/review                 # branch against main (same as /review main)
/review main            # everything since the branch left main, plus uncommitted changes
/review c2ce319         # everything after commit c2ce319 up to HEAD, plus uncommitted changes
/review HEAD~1          # only the last commit, plus uncommitted changes
/review all             # the whole project, no diff
```

**Commit ranges:** the command only takes a base; it always compares `<base>...HEAD`. To review a range
`A..B`, check out `B` (or a branch at `B`) and run `/review A`. Passing `A..B` as the argument is not supported
by the command file.

**Focus points:** the command file has no focus parameter, but `$ARGUMENTS` is free text, so you can add focus
points after the base; Claude reads them as extra context. Put the base first so it stays recognisable:

```text
/review main focus on the retry decorator and D25 duplicate request ids
/review all pay extra attention to checklist F (privacy in logs and error details)
```

## 7. A typical feature from idea to PR

The developer runs the commands, answers at each stop and commits; Claude never commits.

| Step | You type | Claude stops with | You reply |
|------|----------|-------------------|-----------|
| 1 | `/example-map <slug> <one-line story>` | Story and scope | confirm or correct |
| | | Rules R<k>..R<n> (continuing after the highest ID in `doc/spec/`) | accept / edit / add / remove |
| | | Reference data | confirm |
| | | Examples, rule by rule | confirm each |
| | | Open questions + consistency check + verdict | answer questions until READY |
| | | Complete spec file | `write` |
| 2 | *(product owner)* | — | sets `Status: Agreed` in the spec; developer commits |
| 3 | `/api-spec <slug>` | Summary | confirm |
| | | Design decisions A<k>..A<n> + mapping table | accept / change each |
| | | Complete YAML (first feature) or proposal `doc/api/proposals/<slug>.md` (later features) | `write` |
| 4 | first feature: `./mvnw compile` and `scripts/check-contract.sh`; later features: `/contract-change <slug> apply doc/api/proposals/<slug>.md` | first: — ; later: the `/contract-change` stops | generated interfaces/DTOs exist; commit the contract (and the proposal) |
| 5 | `/atdd <slug> R<k>` | Analysis | confirm |
| | | Plan (files, harness, ports) | `go` (approve any `pom.xml` change explicitly) |
| | | Tests red for the right reason + list of missing production types | do not commit yet: red tests are committed with their implementation |
| 6 | `/tdd R<k>-E1` | Current failure + test list | `go` (edit the list if needed) |
| | | MOVED INWARD (new failure) | `/tdd R<k>-E1` again |
| | | GREEN | `./mvnw verify`, then commit the acceptance tests and the implementation together (suggested messages) |
| 7 | repeat 5–6 for each rule, and `/atdd <slug> contract` for contract-level examples | | |
| 8 | `/review main` | Verdict + findings | fix findings in new `/tdd` runs or tasks, re-run `/review main` |
| 9 | *(developer)* | — | `./mvnw verify` green, update `doc/backlog.md`, push and open the PR (no command for this in the repo) |

`<k>` is the first free rule number: 1 for the first feature, otherwise the highest R in `doc/spec/` plus one. `/tdd` finds
the feature from the example ID and runs that feature's `<Feature>AcceptanceIT`.

### Changing the published contract

Once the contract exists, changes go `/contract-change` → `/atdd` → `/tdd` → `/review`. For T19 (`invalidParams`
named a field twice when it broke two constraints):

| Step | You type | Result |
|------|----------|--------|
| 1 | `/contract-change transfer-funds T19 ...` | 1.0.2: A14 guarantees each request field at most once, example `over-long-amount-Problem`; commit `481ccc8` |
| 2 | `/atdd transfer-funds contract` | contract acceptance tests in `TransferApiContractIT` (since renamed `TransfersApiContractIT`; over-long `amount`, `requestId`, `sourceAccountId`), red for the right reason |
| 3 | `/tdd ...` | `FieldViolationsTest`, `TransferControllerTest` → `FieldViolations` (one entry per field, chosen by constraint code, sorted by field name); acceptance tests green, T18/T19 rows removed from the backlog; commit `cf1dab2` |
| 4 | `/review main` | verdict + findings |

When the contract change is documentation only (1.0.3, commit `b77d162`), the hand-over says "none needed" and the
chain ends after step 1.

## 8. Project documents

| Document | Purpose |
|----------|---------|
| [CLAUDE.md](CLAUDE.md) | Project rules for Claude Code and humans: tech stack, commands, package layout, dependency rules, API-first rules, ATDD/TDD workflow, coding conventions, and the boundaries where Claude must ask first (dependencies, specs, contract, test expectations, commits). Loaded automatically by Claude Code. |
| [doc/spec/transfer-funds.md](doc/spec/transfer-funds.md) | The agreed spec (Status: Agreed) from example mapping: story, scope, glossary, reference data, rules R1–R8 with examples, rejection reasons (exact texts), decisions, open questions. Edited by humans only. |
| [doc/backlog.md](doc/backlog.md) | Technical backlog of known gaps (`T<n>`), each naming the test that should drive it. An item is removed only when a test covers it. The open items are the rows of the file. |
| [src/main/resources/openapi/fund-transfer-api.yaml](src/main/resources/openapi/fund-transfer-api.yaml) | The API contract (its version is `info.version` in the file) and single source of truth for the API: design decisions (A-IDs) and the rejection mapping in `info.description`, schemas, and named examples keyed by spec example IDs (plus the contract-level keys listed in `info.description`). Changes need approval. |
| [doc/api/changelog.md](doc/api/changelog.md) | The contract's history, newest first: per version the change, MAJOR/MINOR/PATCH classification, Phase 1 prediction, oasdiff result, decision and backlog item. Written by `/contract-change`. |
| `doc/api/proposals/<slug>.md` | API design of a feature added to the existing contract: A-decisions, mapping rows, YAML fragments, named examples. Written by `/api-spec`, applied by `/contract-change <slug> apply ...`. |
| [.spectral.yaml](.spectral.yaml) | Spectral ruleset for the contract: `spectral:oas`, OWASP 2023, project rules, overrides with reasons. Run through `scripts/check-contract.sh`. |
| [scripts/check-contract.sh](scripts/check-contract.sh) | The contract checks: Spectral and oasdiff (breaking + changelog) against a base ref; exit codes 0/1/2/3. Used by `/contract-change` and `/review`. |
| [.claude/commands/](.claude/commands/) | The Claude Code commands described in section 6. |

The transfer-funds rules (a new spec continues after the highest R in `doc/spec/`):

| Rule | Summary |
|------|---------|
| R1 | Amount greater than zero, at most 2 decimal places |
| R2 | Source and destination both exist and are active |
| R3 | Source and destination are different accounts |
| R4 | Request currency equals the currency of both accounts |
| R5 | No overdraft |
| R6 | Daily transfer limit of the source account per calendar day |
| R7 | An accepted transfer debits and credits exactly the amount; a rejected one changes no balance |
| R8 | Every request has a request identifier; resubmissions execute at most once and get the original outcome |

## 9. Lessons learned

Each line links to the [CLAUDE.md](CLAUDE.md) rule or the file it comes from. `T<n>` are backlog items that have
since been closed; they appear in the git commit messages, not in the current `doc/backlog.md`.

- Write no production code without a failing test that requires it, and make it fail for the right reason —
  [Development workflow](CLAUDE.md#development-workflow-atdd--tdd).
- Error formats are contract-first: a new error case or a new problem field starts as a contract change with a
  named example — [API-first rules](CLAUDE.md#api-first-rules).
- Never change the contract silently to make code easier; propose and wait —
  [API-first rules](CLAUDE.md#api-first-rules).
- The acceptance driver uses `SimpleClientHttpRequestFactory`: through `JdkClientHttpRequestFactory` some POSTs
  sent headers without a body and timed out with 408 (backlog T12) —
  [Development workflow](CLAUDE.md#development-workflow-atdd--tdd).
- Port contract tests run without a test transaction so every call really commits to H2; otherwise the fake
  and the JPA adapter can drift apart unnoticed (T11) —
  [Development workflow](CLAUDE.md#development-workflow-atdd--tdd).
- Inject time through an out port, never `Instant.now()` — this is also where `executedAt` gets its
  second precision (T1) — [Coding conventions](CLAUDE.md#coding-conventions).
- Domain exceptions are unchecked so they cross ports and the `TransactionCallback` unwrapped and roll the
  transaction back — [Coding conventions](CLAUDE.md#coding-conventions).
- Every `@RestControllerAdvice` has an explicit `@Order`; the catch-all rethrows `ErrorResponse` so framework 4xx
  keep their status (T10) — [Coding conventions](CLAUDE.md#coding-conventions).
- JPA entities with an assigned id implement `Persistable`, so a save inserts and a duplicate id fails instead
  of silently merging (T14) — [Coding conventions](CLAUDE.md#coding-conventions).
- Never `@Disabled` or delete a test, and never change a test's expectation, to get green —
  [Boundaries](CLAUDE.md#boundaries---ask-before-doing-any-of-these).
- Prediction is not measurement: for 1.0.1, Phase 1 predicted the right oasdiff rule
  (`request-property-max-length-set`) but the wrong level (WARN instead of ERR), so the command stopped; the PATCH
  classification was the developer's decision, recorded verbatim in the changelog —
  [contract-change.md](.claude/commands/contract-change.md).
- Canary trap: a test built from the real English messages could not tell sort-by-code from sort-by-message, so
  `FieldViolationsTest` uses messages that sort opposite to their codes (T19) —
  [Development workflow](CLAUDE.md#development-workflow-atdd--tdd).
- Accepted oasdiff findings repeat against main until the branch is merged: the 1.0.1 ERR show up again in the
  1.0.2 and 1.0.3 runs — [changelog.md](doc/api/changelog.md).
