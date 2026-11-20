# Feature: Transfer Funds

- **Slug:** transfer-funds
- **Status:** Agreed           <!-- becomes Agreed only when the product owner says so -->
- **Last updated:** 2026-11-15

## Story
As a bank customer, I want to transfer money from one account to another account in the same bank, so that I can move funds where I need them, immediately, without using an external payment network.

## Scope
**In scope**
- Moving an amount from a source account (the account the request says to debit) to a destination account at the same bank, including another customer's account.
- Checking that both accounts exist and can be used for a transfer.
- Checking that the amount is valid (positive, at most 2 decimal places).
- Checking that the source account has enough funds.
- Transfers between accounts with different currencies are rejected.
- A daily transfer limit per source account.
- Both balances change together, or neither changes (technical guarantee; verified outside this spec).
- If the same transfer request is submitted more than once (e.g. a retry after a network failure), the money is moved only once and the original outcome is returned (simultaneous submissions: technical guarantee; verified outside this spec).
- Telling the customer whether the transfer was accepted or rejected, and why.

**Out of scope**
- Transfers to other banks (domestic or international).
- Currency conversion.
- Currencies other than INR and USD.
- Scheduled, future-dated or recurring transfers.
- Fees and charges.
- Cancelling or reversing a transfer once it is done.
- Customer login and authentication.
- Verifying that the requester owns the source account.
- Per-transfer limits.
- Customer-entered transfer reference/description.
- Closed accounts.
- Querying the remaining daily transfer limit (candidate future story).
- Expiry of request identifiers (candidate future story).
- Notifications (email, SMS, push).
- Viewing transaction history or statements.
- Fraud screening and approval workflows.

## Glossary
| Term | Meaning |
|------|---------|
| Source account | The account the request says to debit. |
| Destination account | The account at the same bank that the request says to credit; it may belong to any customer. |
| Transfer amount | The amount of money to move, stated in the request together with the transfer currency. |
| Transfer currency | The currency stated in the request; must be INR or USD. |
| Request identifier | An identifier the customer supplies with every transfer request; unique across the whole bank. Used to recognise a resubmitted request. |
| Transfer identifier | A new, unique identifier the bank assigns to an accepted transfer. |
| Accepted transfer | A transfer that passed all rules and was executed: the source is debited and the destination credited. |
| Rejected transfer | A transfer that failed a rule; no balance changes and nothing is remembered against its request identifier. |
| Outcome | What the customer is told about an accepted transfer: transfer identifier, request identifier, source account, destination account, amount, currency, status accepted, and execution date/time. Never includes a balance. |
| Daily transfer limit | The maximum total of accepted transfers from one source account on one day; set per account. |
| Day | A calendar day from 00:00 to 24:00 in time zone Asia/Kolkata. |
| ACTIVE | Account status: the account can send and receive transfers. |
| FROZEN | Account status: the account can neither send nor receive transfers. |
| Invalid request | A request refused by the API contract before any business rule is checked (missing details, malformed identifier, unsupported currency). |

## Reference data

**Clock**

| Item | Value |
|------|-------|
| Current date/time | 2026-11-15 10:00 Asia/Kolkata (unless an example says otherwise) |
| Time zone for "day" | Asia/Kolkata |

**Accounts**

| Account | Owner | Currency | Balance | Status | Daily transfer limit |
|---------|-------|----------|---------|--------|----------------------|
| ACC-1001 | Asha | INR | 100,000.00 INR | ACTIVE | 25,000.00 INR |
| ACC-1002 | Asha | INR | 5,000.00 INR | ACTIVE | 25,000.00 INR |
| ACC-2001 | Ravi | INR | 2,000.00 INR | ACTIVE | 10,000.00 INR |
| ACC-3001 | Meera | INR | 1,000.00 INR | FROZEN | 25,000.00 INR |
| ACC-4001 | John | USD | 1,000.00 USD | ACTIVE | 1,000.00 USD |

**Non-existent account:** ACC-9999 (no such account at the bank).

**Supported currencies:** INR and USD (both with 2 decimal places).

**Prior transfers:** none today for any account, unless an example's "Given" says otherwise.

**Request identifiers:** REQ-nnnn. Each rule uses its own block (REQ-000x for R1, REQ-001x for R2, REQ-002x for R3, ...). Each example uses a fresh identifier unless it is testing R8.

## Rules and examples

Check order (D10, D11, D16, D19, D26): invalid requests (missing details, malformed identifiers, unsupported currencies) are refused by the API contract before any business rule. Then R8 is checked, then R1 to R6 in order. Within R2 and R4 the source is checked before the destination. Exactly one reason is reported: the first rule that fails.

### R1 - The transfer amount must be greater than zero and have at most 2 decimal places.
Note: 2 decimal places holds because all supported currencies use 2 decimal places. Adding a currency with a different number of decimals requires revisiting R1. Decimal places are counted on the value, not on how it is written (D14).

| ID | Given | When | Then |
|----|-------|------|------|
| R1-E1 | Reference data | Transfer 100.00 INR from ACC-1001 to ACC-1002, request REQ-0001 | Accepted. ACC-1001 balance becomes 99,900.00 INR; ACC-1002 balance becomes 5,100.00 INR. |
| R1-E2 | Reference data | Transfer 0.01 INR from ACC-1001 to ACC-1002, request REQ-0002 | Accepted (smallest valid amount). ACC-1001 balance becomes 99,999.99 INR; ACC-1002 balance becomes 5,000.01 INR. |
| R1-E3 | Reference data | Transfer 0.00 INR from ACC-1001 to ACC-1002, request REQ-0003 | Rejected: the amount must be greater than zero. No balance changes. |
| R1-E4 | Reference data | Transfer -50.00 INR from ACC-1001 to ACC-1002, request REQ-0004 | Rejected: the amount must be greater than zero. No balance changes. |
| R1-E5 | Reference data | Transfer 10.005 INR from ACC-1001 to ACC-1002, request REQ-0005 | Rejected: the amount has more than 2 decimal places. No balance changes. |
| R1-E6 | Reference data | Transfer 10.000 INR from ACC-1001 to ACC-1002, request REQ-0006 | Accepted as 10.00 INR. ACC-1001 balance becomes 99,990.00 INR; ACC-1002 balance becomes 5,010.00 INR. |

### R2 - The source and destination accounts must both exist and both be active.
Any problem with the destination gives one neutral reason (D17). The source gets specific reasons, with "does not exist" checked before "frozen" (D16).

| ID | Given | When | Then |
|----|-------|------|------|
| R2-E1 | Reference data | Transfer 500.00 INR from ACC-1001 to ACC-2001 (another customer's account), request REQ-0011 | Accepted. ACC-1001 balance becomes 99,500.00 INR; ACC-2001 balance becomes 2,500.00 INR. |
| R2-E2 | Reference data | Transfer 100.00 INR from ACC-9999 to ACC-1002, request REQ-0012 | Rejected: the source account does not exist. No balance changes. |
| R2-E3 | Reference data | Transfer 100.00 INR from ACC-1001 to ACC-9999, request REQ-0013 | Rejected: the destination account cannot receive transfers. No balance changes. |
| R2-E4 | Reference data (ACC-3001 is FROZEN, balance 1,000.00 INR) | Transfer 100.00 INR from ACC-3001 to ACC-1002, request REQ-0014 | Rejected: the source account is frozen. No balance changes. |
| R2-E5 | Reference data (ACC-3001 is FROZEN) | Transfer 100.00 INR from ACC-1001 to ACC-3001, request REQ-0015 | Rejected: the destination account cannot receive transfers. No balance changes. |
| R2-E6 | Reference data | Transfer 100.00 INR from ACC-9999 to ACC-3001, request REQ-0016 | Rejected: the source account does not exist. No balance changes. |

### R3 - The source and destination must be two different accounts.
| ID | Given | When | Then |
|----|-------|------|------|
| R3-E1 | Reference data | Transfer 200.00 INR from ACC-1002 to ACC-1001 (different accounts, same owner), request REQ-0021 | Accepted. ACC-1002 balance becomes 4,800.00 INR; ACC-1001 balance becomes 100,200.00 INR. |
| R3-E2 | Reference data | Transfer 100.00 INR from ACC-1001 to ACC-1001, request REQ-0022 | Rejected: the source and destination must be different accounts. No balance changes. |
| R3-E3 | Reference data (ACC-3001 is FROZEN) | Transfer 100.00 INR from ACC-3001 to ACC-3001, request REQ-0023 | Rejected: the source account is frozen (R2 is checked before R3). No balance changes. |

### R4 - The transfer currency stated in the request must be the same as the currency of both accounts.
A mismatch with the destination gives the neutral reason. The source currency is checked before the destination currency (D19).

| ID | Given | When | Then |
|----|-------|------|------|
| R4-E1 | Reference data | Transfer 300.00 INR from ACC-1001 (INR) to ACC-2001 (INR), request REQ-0031 | Accepted. ACC-1001 balance becomes 99,700.00 INR; ACC-2001 balance becomes 2,300.00 INR. |
| R4-E2 | Reference data | Transfer 100.00 USD from ACC-1001 (INR) to ACC-1002 (INR), request REQ-0032 | Rejected: the currency does not match the source account (both accounts mismatch; the source is checked before the destination, D19). No balance changes. |
| R4-E3 | Reference data | Transfer 100.00 INR from ACC-1001 (INR) to ACC-4001 (USD), request REQ-0033 | Rejected: the destination account cannot receive transfers. No balance changes. |
| R4-E4 | Reference data | Transfer 100.00 USD from ACC-4001 (USD) to ACC-1001 (INR), request REQ-0034 | Rejected: the destination account cannot receive transfers (the source currency matches, the destination's does not). No balance changes. |
| R4-E5 | Reference data | Transfer 100.00 USD from ACC-1001 (INR) to ACC-4001 (USD), request REQ-0035 | Rejected: the currency does not match the source account. No balance changes. |

### R5 - The source account's balance must be at least the transfer amount (no overdraft).
The reason never states the balance (D13).

| ID | Given | When | Then |
|----|-------|------|------|
| R5-E1 | Reference data | Transfer 1,500.00 INR from ACC-2001 to ACC-1001, request REQ-0041 | Accepted. ACC-2001 balance becomes 500.00 INR; ACC-1001 balance becomes 101,500.00 INR. |
| R5-E2 | Reference data | Transfer 2,000.00 INR from ACC-2001 to ACC-1001, request REQ-0042 | Accepted (exactly the full balance). ACC-2001 balance becomes 0.00 INR; ACC-1001 balance becomes 102,000.00 INR. |
| R5-E3 | Reference data | Transfer 2,000.01 INR from ACC-2001 to ACC-1001, request REQ-0043 | Rejected: insufficient funds in the source account. No balance changes. |
| R5-E4 | Reference data | Transfer 10,000.01 INR from ACC-2001 to ACC-1001, request REQ-0044 | Rejected: insufficient funds in the source account (R5 is checked before R6, although the daily limit is also exceeded). No balance changes. |

### R6 - The total of accepted transfers from a source account on one calendar day, including this one, must not exceed that account's daily transfer limit.
The reason never states the remaining limit (D21).

| ID | Given | When | Then |
|----|-------|------|------|
| R6-E1 | Today at 2026-11-15 09:00 Asia/Kolkata, an accepted transfer of 20,000.00 INR from ACC-1001 to ACC-1002 (ACC-1001 balance now 80,000.00 INR, ACC-1002 balance now 25,000.00 INR) | At 10:00, transfer 5,000.00 INR from ACC-1001 to ACC-1002, request REQ-0051 | Accepted (day total exactly 25,000.00 INR). ACC-1001 balance becomes 75,000.00 INR; ACC-1002 balance becomes 30,000.00 INR. |
| R6-E2 | Same as R6-E1 | At 10:00, transfer 5,000.01 INR from ACC-1001 to ACC-1002, request REQ-0052 | Rejected: the daily transfer limit of the source account would be exceeded. No balance changes. |
| R6-E3 | Reference data (no transfers today) | Transfer 25,000.01 INR from ACC-1001 to ACC-1002, request REQ-0053 | Rejected: the daily transfer limit of the source account would be exceeded. No balance changes. |
| R6-E4 | On 2026-11-14 at 23:59 Asia/Kolkata, an accepted transfer of 25,000.00 INR from ACC-1001 to ACC-1002 (ACC-1001 balance now 75,000.00 INR, ACC-1002 balance now 30,000.00 INR). Current time is 2026-11-15 00:00 Asia/Kolkata. | Transfer 25,000.00 INR from ACC-1001 to ACC-1002, request REQ-0054 | Accepted (a new day has started). ACC-1001 balance becomes 50,000.00 INR; ACC-1002 balance becomes 55,000.00 INR. |
| R6-E5 | Today at 09:00 Asia/Kolkata, a transfer of 30,000.00 INR from ACC-1001 to ACC-1002 was rejected. Balances unchanged from reference data. | At 10:00, transfer 25,000.00 INR from ACC-1001 to ACC-1002, request REQ-0055 | Accepted (rejected transfers do not count). ACC-1001 balance becomes 75,000.00 INR; ACC-1002 balance becomes 30,000.00 INR. |
| R6-E6 | Today at 09:00 Asia/Kolkata, an accepted transfer of 5,000.00 INR from ACC-1002 to ACC-1001 (ACC-1002 balance now 0.00 INR, ACC-1001 balance now 105,000.00 INR) | At 10:00, transfer 25,000.00 INR from ACC-1001 to ACC-1002, request REQ-0056 | Accepted (money received does not count toward ACC-1001's limit). ACC-1001 balance becomes 80,000.00 INR; ACC-1002 balance becomes 25,000.00 INR. |

### R7 - An accepted transfer debits the source account and credits the destination account by exactly the transfer amount. A rejected transfer changes no balance.
| ID | Given | When | Then |
|----|-------|------|------|
| R7-E1 | Reference data. Current time 2026-11-15 10:00 Asia/Kolkata. | Transfer 1,234.56 INR from ACC-1001 to ACC-2001, request REQ-0061 | Accepted. The customer receives this outcome: a new, unique transfer identifier assigned by the bank, request identifier REQ-0061, source account ACC-1001, destination account ACC-2001, amount 1,234.56 INR, status accepted, executed at 2026-11-15 10:00 Asia/Kolkata. ACC-1001 balance becomes 98,765.44 INR; ACC-2001 balance becomes 3,234.56 INR. All other accounts are unchanged. |
| R7-E2 | Reference data | Transfer 2,000.01 INR from ACC-2001 to ACC-1001, request REQ-0062 | Rejected: insufficient funds in the source account. No balance changes: ACC-2001 stays at 2,000.00 INR and ACC-1001 stays at 100,000.00 INR. No transfer is recorded. |

### R8 - Every transfer request must carry a request identifier. A request submitted more than once with the same identifier is executed at most once, and every resubmission gets the original outcome.
A missing request identifier is enforced by the API contract as a required field, before any business rule (D26). Only accepted transfers are remembered (D9), forever (D24), and identifiers are unique across the whole bank (D12).

| ID | Given | When | Then |
|----|-------|------|------|
| R8-E1 | Today at 10:00 Asia/Kolkata, request REQ-0071 was accepted: 1,000.00 INR from ACC-1001 to ACC-2001 (ACC-1001 balance now 99,000.00 INR, ACC-2001 balance now 3,000.00 INR) | At 10:05, request REQ-0071 is submitted again with the same details: 1,000.00 INR from ACC-1001 to ACC-2001 | Not executed again. The customer receives the original outcome (as in R7-E1): the same transfer identifier, request identifier REQ-0071, status accepted, executed at 10:00. No balance changes: ACC-1001 stays at 99,000.00 INR, ACC-2001 at 3,000.00 INR. |
| R8-E2 | Reference data | Transfer 100.00 INR from ACC-1001 to ACC-1002 with no request identifier | Rejected: a request identifier is required. No balance changes. |
| R8-E3 | Same as R8-E1 | At 10:05, request REQ-0071 is submitted with a different amount: 2,000.00 INR from ACC-1001 to ACC-2001 | Rejected: the request identifier has already been used for a different transfer. No balance changes. The original transfer REQ-0071 is unaffected. |
| R8-E4 | Same as R8-E1 | At 10:05, request REQ-0071 is submitted for a different source and destination: 1,000.00 INR from ACC-2001 to ACC-1002 | Rejected: the request identifier has already been used for a different transfer (identifiers are unique across the whole bank). No balance changes. |
| R8-E5 | Today at 10:00, request REQ-0075 was accepted: 2,000.00 INR from ACC-2001 to ACC-1001 (ACC-2001 balance now 0.00 INR, ACC-1001 balance now 102,000.00 INR) | At 10:05, request REQ-0075 is submitted again with the same details | Not executed again. The customer receives the original accepted outcome, not "insufficient funds in the source account", because R8 is checked first. No balance changes: ACC-2001 stays at 0.00 INR, ACC-1001 at 102,000.00 INR. |
| R8-E6 | Today at 09:00, request REQ-0076 (2,000.01 INR from ACC-2001 to ACC-1001) was rejected: insufficient funds in the source account. At 09:30, request REQ-0077 was accepted: 500.00 INR from ACC-1001 to ACC-2001 (ACC-2001 balance now 2,500.00 INR, ACC-1001 balance now 99,500.00 INR). | At 10:00, request REQ-0076 is submitted again: 2,000.01 INR from ACC-2001 to ACC-1001 | Evaluated as a new request (rejected requests are not remembered) and accepted. ACC-2001 balance becomes 499.99 INR; ACC-1001 balance becomes 101,500.01 INR. |

## Rejection reasons
Acceptance tests and API error codes must use exactly these reasons.

| Reason (exact text) | Rule | Checked by | Examples |
|---------------------|------|------------|----------|
| a request identifier is required | R8 | API contract (D26) | R8-E2 |
| the request identifier has already been used for a different transfer | R8 | Business rule | R8-E3, R8-E4 |
| the amount must be greater than zero | R1 | Business rule | R1-E3, R1-E4 |
| the amount has more than 2 decimal places | R1 | Business rule | R1-E5 |
| the source account does not exist | R2 | Business rule | R2-E2, R2-E6 |
| the source account is frozen | R2 | Business rule | R2-E4, R3-E3 |
| the destination account cannot receive transfers | R2, R4 | Business rule | R2-E3, R2-E5, R4-E3, R4-E4 |
| the source and destination must be different accounts | R3 | Business rule | R3-E2 |
| the currency does not match the source account | R4 | Business rule | R4-E2, R4-E5 |
| insufficient funds in the source account | R5 | Business rule | R5-E3, R5-E4, R7-E2 |
| the daily transfer limit of the source account would be exceeded | R6 | Business rule | R6-E2, R6-E3 |

## Decisions
| ID | Question | Decision |
|----|----------|----------|
| D1 | Can the destination belong to another customer? | Yes. The destination can be any account at the same bank, including another customer's account. |
| D2 | Are transfer limits in scope? | A daily transfer limit per source account is in scope. A per-transfer limit is out of scope. |
| D3 | Is a customer-entered transfer reference/description in scope? | No, out of scope. |
| D4 | Does the customer state a currency with the amount? | Yes. The request states an amount and a currency; the currency must equal both accounts' currency (R4). |
| D5 | Which account statuses exist? | Only ACTIVE and FROZEN. A FROZEN account can neither send nor receive. Closed accounts are out of scope. |
| D6 | When does a "day" start and end for the daily limit? | The calendar day 00:00-24:00 in time zone Asia/Kolkata. |
| D7 | Is the daily limit the same for every account? | No. Each account has its own daily transfer limit, defined in the reference data. |
| D8 | How is a repeated request recognised? | The customer supplies a mandatory request identifier with every request. The same identifier with different details (accounts, amount or currency) is rejected, and the original transfer is unaffected. |
| D9 | Does a resubmitted rejected request get its original rejection? | No. Only accepted transfers are remembered against their request identifier. A resubmitted rejected request is evaluated again as a new request. |
| D10 | When several rules fail, how many reasons are reported? | Exactly one. R8 is checked first, then R1 to R6 in order; the first rule that fails gives the reason. |
| D11 | Where does the missing-identifier requirement belong? | It is folded into R8 as a business requirement; it is enforced by the API contract before any business rule (see D26). The story keeps 8 rules. |
| D12 | Is a request identifier unique bank-wide or per account? | Unique across the whole bank. |
| D13 | What does "the original outcome" contain? | Transfer details only: transfer identifier, request identifier, source account, destination account, amount, currency, status accepted, execution date/time. It never includes a balance, because the destination may belong to another customer. The same applies to rejection reasons: "insufficient funds in the source account" does not state the balance. |
| D14 | How are decimal places counted? | On the value, not on how it is written. 100 is accepted as 100.00, 10.5 as 10.50, and 10.000 as 10.00. 10.005 is rejected. |
| D15 | Is there a business upper limit on the amount? | No; R5 and R6 already cap it. Any technical size limit is an API contract concern. |
| D16 | Which R2 reason is reported when several apply? | The source is checked before the destination. For the source, "does not exist" is checked before "frozen". |
| D17 | Should destination account problems be revealed? | No. Any problem with the destination (does not exist or frozen) gives one neutral reason: "the destination account cannot receive transfers". The source keeps its specific reasons. |
| D18 | How are account identifiers compared? | Exactly as written. Identifier format is an API contract concern; a malformed identifier is refused as an invalid request before any business rule is checked. |
| D19 | How are currency mismatches reported? | A destination currency mismatch gives the neutral reason "the destination account cannot receive transfers". A source currency mismatch gives "the currency does not match the source account". The source is checked before the destination. |
| D20 | Which currencies are supported? | INR and USD only (both with 2 decimal places). Any other currency code is refused as an invalid request by the API contract before any business rule is checked. |
| D21 | Should the daily-limit reason state the remaining amount? | No. The reason is "the daily transfer limit of the source account would be exceeded", without the remaining amount. Querying the remaining limit is a candidate future story. |
| D22 | Transfer identifier form and execution-time precision? | API contract concerns. The spec only states "a new, unique transfer identifier assigned by the bank" and the execution date/time. |
| D23 | Does all-or-nothing need a business example? | No. Both balances change together or neither changes; this is a technical guarantee, in scope and verified outside this spec. |
| D24 | How long is an accepted request identifier remembered? | Forever (no expiry) for this story. Expiry is a candidate future story. |
| D25 | Does "executed at most once" under simultaneous identical requests need a business example? | No. It is a technical guarantee, in scope and verified outside this spec. |
| D26 | How are requests with missing details handled? | A request missing the amount, currency, source account, destination account or request identifier is refused as an invalid request by the API contract, before any business rule is checked. R8 and R8-E2 keep stating the business requirement for a request identifier. |

## Open questions
| ID | Question | Impact |
|----|----------|--------|
| - | None | - |
