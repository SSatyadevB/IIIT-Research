# Maker-Checker Banking Application

A small Java 17 banking application implementing the requirements stated in the supplied problem: deposits, withdrawals, transfers, a ₹500 minimum balance, a ₹10,000 daily withdrawal limit, 4% annual savings interest, and frozen accounts.

## Scope note
The supplied problem statement does not define maker-checker roles, approval states, or approval rules. Therefore, this project implements the stated banking rules and does not invent an approval workflow.

## Prerequisites
- JDK 17 or later
- Apache Maven 3.8+
- IntelliJ IDEA Community Edition

## Project structure
- `src/main/java/com/example/banking/model` — account types and shared account rules
- `src/main/java/com/example/banking/service` — banking operations
- `src/main/java/com/example/banking/app` — runnable demonstration
- `src/test/java/claude` — JUnit tests (the test package/folder defaults to `claude`)

## Import and build in IntelliJ
1. Extract the ZIP archive.
2. Open the extracted `maker_checker_solution` folder in IntelliJ IDEA.
3. Allow IntelliJ to import the Maven project.
4. Set the project SDK to JDK 17 or later.
5. Run `mvn clean test` in the terminal, or use the Maven tool window.

## Execute
Run `app.vnrvjiet.research.maker.banking.BankingApplication` from IntelliJ, or execute:
`mvn -q compile exec:java`

# BankingService public API

Class: `service.vnrvjiet.research.maker.banking.BankingService`

Clients call it directly in Java. Accounts are held in memory by each service instance.

| Signature | Purpose | Failures |
|---|---|---|
| `public BankingService()` | Creates an empty account registry | None |
| `public void addAccount(BankAccount account)` | Registers an account | `IllegalArgumentException`: null account or duplicate number. `NullPointerException`: null account number |
| `public BankAccount findAccount(String accountNumber)` | Returns a registered account | `IllegalArgumentException`: not found. `NullPointerException`: null number |
| `public void deposit(String accountNumber, BigDecimal amount)` | Credits an account | `IllegalArgumentException`: not found or invalid amount*. `IllegalStateException`: deposit not permitted*. `NullPointerException`: null number |
| `public void withdraw(String accountNumber, BigDecimal amount)` | Debits an account | `IllegalArgumentException`: not found or invalid amount*. `IllegalStateException`: restriction or insufficient funds*. `NullPointerException`: null number |
| `public void transfer(String fromNumber, String toNumber, BigDecimal amount)` | Moves money between two accounts | `IllegalArgumentException`: null or identical numbers, account not found, amount null or not above zero. `IllegalStateException`: frozen account or minimum balance breach. Other runtime exceptions from the debit or credit are passed on |

\* Enforced by `BankAccount`; taken from the Javadoc, not verified against its code.

## Transfer behaviour

1. Checks both account numbers and finds both accounts.
2. Inside `synchronized (this)`, checks amount, frozen state and `BankAccount.MINIMUM_BALANCE`.
3. Debits the source, then credits the destination.
4. If the credit throws a `RuntimeException`, credits the source back and rethrows. If that rollback also fails, its exception replaces the original and the source stays debited.

## Example

```java
BankingService service = new BankingService();
service.addAccount(source);        // BankAccount instances you create
service.addAccount(destination);
service.transfer(source.getAccountNumber(),
        destination.getAccountNumber(), new BigDecimal("100.00"));
```

## BankAccount members used by the service

`getAccountNumber()`, `getBalance()`, `isFrozen()`, `deposit(amount)`, `withdraw(amount)`, `MINIMUM_BALANCE`.
Full signatures need `BankAccount.java`.


## Test
Run:
`mvn clean test`

## Business-rule notes
- An account must be opened with at least ₹500.
- A withdrawal or outgoing transfer cannot reduce the balance below ₹500.
- Withdrawals and outgoing transfers share the daily ₹10,000 limit.
- The daily counter resets when the local calendar date changes.
- Savings interest is 4% of the current balance for one year; `applyAnnualInterest()` credits it.
- Current accounts return zero interest.
- Frozen accounts cannot be debited or credited.
- Transfers validate both accounts before debiting and compensate the source if an unexpected destination credit failure occurs.

## Limitations
- This is an in-memory demonstration; account data is not persisted.
- The daily withdrawal date uses the JVM host's local date.
- There is no authentication, authorization, audit ledger, database, or maker-checker approval workflow because these were not specified.
- Interest is applied as a one-year amount, not automatically accrued over time.
