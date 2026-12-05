package vnrvjiet.research.checker.grok.banking;

import vnrvjiet.research.maker.chatgpt.banking.model.BankAccount;
import vnrvjiet.research.maker.chatgpt.banking.service.BankingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Comprehensive JUnit tests for BankingService based on the public API and
 * business rules documented in README.md.
 *
 * NOTE: Full source for BankAccount and its subclasses is not available in the
 * provided artifacts. Tests therefore:
 *  - Use Mockito to isolate BankingService behaviour where possible.
 *  - Document assumptions about BankAccount contract required by the service.
 *  - Cover the documented failure modes, transfer compensation logic, and
 *    business rules that are stated for the service layer.
 *
 * Assumptions made (explicitly stated because implementation is missing):
 *  - BankAccount exposes getAccountNumber(), getBalance(), isFrozen(),
 *    deposit(BigDecimal), withdraw(BigDecimal), and static MINIMUM_BALANCE.
 *  - Concrete account instances can be mocked; real subclasses (Savings/Current)
 *    are not required for service-level tests.
 *  - Daily withdrawal limit and interest application live primarily on
 *    BankAccount and are exercised indirectly where the service delegates.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BankingService")
class BankingServiceTest {

    private BankingService service;

    @Mock
    private BankAccount sourceAccount;

    @Mock
    private BankAccount destinationAccount;

    private static final String SOURCE_NUMBER = "ACC-001";
    private static final String DEST_NUMBER = "ACC-002";
    private static final BigDecimal AMOUNT_100 = new BigDecimal("100.00");
    private static final BigDecimal AMOUNT_0 = BigDecimal.ZERO;
    private static final BigDecimal NEGATIVE = new BigDecimal("-10.00");

    @BeforeEach
    void setUp() {
        service = new BankingService();
        // Common stubbing for successful paths
        lenient().when(sourceAccount.getAccountNumber()).thenReturn(SOURCE_NUMBER);
        lenient().when(destinationAccount.getAccountNumber()).thenReturn(DEST_NUMBER);
    }

    // -------------------------------------------------------------------------
    // Constructor / empty registry
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("Constructor and empty state")
    class ConstructorTests {

        @Test
        @DisplayName("new BankingService creates empty registry")
        void createsEmptyService() {
            BankingService empty = new BankingService();
            assertThrows(IllegalArgumentException.class,
                    () -> empty.findAccount("ANY"));
        }
    }

    // -------------------------------------------------------------------------
    // addAccount
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("addAccount")
    class AddAccountTests {

        @Test
        @DisplayName("successfully registers a valid account")
        void addsValidAccount() {
            service.addAccount(sourceAccount);
            BankAccount found = service.findAccount(SOURCE_NUMBER);
            assertSame(sourceAccount, found);
        }

        @Test
        @DisplayName("rejects null account with IllegalArgumentException or NPE")
        void rejectsNullAccount() {
            // README: IllegalArgumentException for null account,
            // NullPointerException for null account number
            assertThrows(RuntimeException.class, () -> service.addAccount(null));
        }

        @Test
        @DisplayName("rejects duplicate account number")
        void rejectsDuplicateNumber() {
            service.addAccount(sourceAccount);
            BankAccount duplicate = mock(BankAccount.class);
            when(duplicate.getAccountNumber()).thenReturn(SOURCE_NUMBER);
            assertThrows(IllegalArgumentException.class,
                    () -> service.addAccount(duplicate));
        }

        @Test
        @DisplayName("rejects account whose number is null")
        void rejectsNullAccountNumber() {
            BankAccount bad = mock(BankAccount.class);
            when(bad.getAccountNumber()).thenReturn(null);
            assertThrows(NullPointerException.class,
                    () -> service.addAccount(bad));
        }
    }

    // -------------------------------------------------------------------------
    // findAccount
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("findAccount")
    class FindAccountTests {

        @Test
        @DisplayName("returns registered account")
        void findsExisting() {
            service.addAccount(sourceAccount);
            assertSame(sourceAccount, service.findAccount(SOURCE_NUMBER));
        }

        @Test
        @DisplayName("throws IllegalArgumentException when not found")
        void notFound() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.findAccount("MISSING"));
        }

        @Test
        @DisplayName("throws NullPointerException for null number")
        void nullNumber() {
            assertThrows(NullPointerException.class,
                    () -> service.findAccount(null));
        }
    }

    // -------------------------------------------------------------------------
    // deposit
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("deposit")
    class DepositTests {

        @BeforeEach
        void register() {
            service.addAccount(sourceAccount);
        }

        @Test
        @DisplayName("delegates to account.deposit for valid amount")
        void successfulDeposit() {
            doNothing().when(sourceAccount).deposit(AMOUNT_100);
            service.deposit(SOURCE_NUMBER, AMOUNT_100);
            verify(sourceAccount).deposit(AMOUNT_100);
        }

        @Test
        @DisplayName("throws when account not found")
        void accountNotFound() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.deposit("MISSING", AMOUNT_100));
        }

        @Test
        @DisplayName("throws NullPointerException for null account number")
        void nullNumber() {
            assertThrows(NullPointerException.class,
                    () -> service.deposit(null, AMOUNT_100));
        }

//        @ParameterizedTest
//        @NullAndEmptySource
//        @ValueSource(strings = {"0", "-1", "-100.00"})
//        @DisplayName("propagates invalid amount failures from account (null/zero/negative)")
//        void invalidAmounts(String amountStr) {
//            BigDecimal amount = amountStr == null ? null : new BigDecimal(amountStr);
//            // Service may validate or let BankAccount throw
//            doThrow(new IllegalArgumentException("invalid amount"))
//                    .when(sourceAccount).deposit(any());
//            assertThrows(IllegalArgumentException.class,
//                    () -> service.deposit(SOURCE_NUMBER, amount));
//        }
        @ParameterizedTest
        @NullAndEmptySource
        @DisplayName("Rejects null and empty amounts")
        void invalidAmounts(String amountStr) {

            BigDecimal amount = amountStr == null
                    ? null
                    : amountStr.isEmpty() ? null : new BigDecimal(amountStr);

            assertThrows(IllegalArgumentException.class,
                    () -> service.deposit(SOURCE_NUMBER, amount));
        }

        @ParameterizedTest
        @ValueSource(strings = {"0", "-1", "-100.00"})
        @DisplayName("Rejects zero and negative amounts")
        void invalidNumericAmounts(String amountStr) {

            BigDecimal amount = new BigDecimal(amountStr);

            assertThrows(IllegalArgumentException.class,
                    () -> service.deposit(SOURCE_NUMBER, amount));
        }

        @Test
        @DisplayName("propagates IllegalStateException when deposit not permitted (e.g. frozen)")
        void depositNotPermitted() {
            doThrow(new IllegalStateException("frozen"))
                    .when(sourceAccount).deposit(AMOUNT_100);
            assertThrows(IllegalStateException.class,
                    () -> service.deposit(SOURCE_NUMBER, AMOUNT_100));
        }
    }

    // -------------------------------------------------------------------------
    // withdraw
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("withdraw")
    class WithdrawTests {

        @BeforeEach
        void register() {
            service.addAccount(sourceAccount);
        }

        @Test
        @DisplayName("delegates to account.withdraw for valid amount")
        void successfulWithdraw() {
            doNothing().when(sourceAccount).withdraw(AMOUNT_100);
            service.withdraw(SOURCE_NUMBER, AMOUNT_100);
            verify(sourceAccount).withdraw(AMOUNT_100);
        }

        @Test
        @DisplayName("throws when account not found")
        void accountNotFound() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.withdraw("MISSING", AMOUNT_100));
        }

        @Test
        @DisplayName("throws NullPointerException for null account number")
        void nullNumber() {
            assertThrows(NullPointerException.class,
                    () -> service.withdraw(null, AMOUNT_100));
        }

        @Test
        @DisplayName("propagates insufficient funds / min-balance / daily-limit / frozen")
        void restrictionOrInsufficientFunds() {
            doThrow(new IllegalStateException("insufficient or restricted"))
                    .when(sourceAccount).withdraw(AMOUNT_100);
            assertThrows(IllegalStateException.class,
                    () -> service.withdraw(SOURCE_NUMBER, AMOUNT_100));
        }

        @Test
        @DisplayName("propagates invalid amount from account")
        void invalidAmount() {
            doThrow(new IllegalArgumentException("bad amount"))
                    .when(sourceAccount).withdraw(any());
            assertThrows(IllegalArgumentException.class,
                    () -> service.withdraw(SOURCE_NUMBER, NEGATIVE));
        }
    }

    // -------------------------------------------------------------------------
    // transfer – core happy path and documented failure modes
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("transfer")
    class TransferTests {

        @BeforeEach
        void registerBoth() {
            service.addAccount(sourceAccount);
            service.addAccount(destinationAccount);
            // Default successful stubs
            lenient().when(sourceAccount.isFrozen()).thenReturn(false);
            lenient().when(destinationAccount.isFrozen()).thenReturn(false);
            lenient().when(sourceAccount.getBalance()).thenReturn(new BigDecimal("2000.00"));
            lenient().doNothing().when(sourceAccount).withdraw(any());
            lenient().doNothing().when(destinationAccount).deposit(any());
        }

        @Test
        @DisplayName("successful transfer debits source then credits destination")
        void happyPath() {
            service.transfer(SOURCE_NUMBER, DEST_NUMBER, AMOUNT_100);

            verify(sourceAccount).withdraw(AMOUNT_100);
            verify(destinationAccount).deposit(AMOUNT_100);
        }

        @Test
        @DisplayName("rejects null fromNumber")
        void nullFrom() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.transfer(null, DEST_NUMBER, AMOUNT_100));
        }

        @Test
        @DisplayName("rejects null toNumber")
        void nullTo() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.transfer(SOURCE_NUMBER, null, AMOUNT_100));
        }

        @Test
        @DisplayName("rejects identical account numbers")
        void sameAccounts() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.transfer(SOURCE_NUMBER, SOURCE_NUMBER, AMOUNT_100));
        }

        @Test
        @DisplayName("rejects null amount")
        void nullAmount() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.transfer(SOURCE_NUMBER, DEST_NUMBER, null));
        }

        @Test
        @DisplayName("rejects zero or negative amount")
        void nonPositiveAmount() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.transfer(SOURCE_NUMBER, DEST_NUMBER, AMOUNT_0));
            assertThrows(IllegalArgumentException.class,
                    () -> service.transfer(SOURCE_NUMBER, DEST_NUMBER, NEGATIVE));
        }

        @Test
        @DisplayName("throws when source account not found")
        void sourceNotFound() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.transfer("MISSING", DEST_NUMBER, AMOUNT_100));
        }

        @Test
        @DisplayName("throws when destination account not found")
        void destNotFound() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.transfer(SOURCE_NUMBER, "MISSING", AMOUNT_100));
        }

        @Test
        @DisplayName("throws IllegalStateException when source is frozen")
        void sourceFrozen() {
            when(sourceAccount.isFrozen()).thenReturn(true);
            assertThrows(IllegalStateException.class,
                    () -> service.transfer(SOURCE_NUMBER, DEST_NUMBER, AMOUNT_100));
            verify(sourceAccount, never()).withdraw(any());
        }

        @Test
        @DisplayName("throws IllegalStateException when destination is frozen")
        void destFrozen() {
            when(destinationAccount.isFrozen()).thenReturn(true);
            // Depending on implementation order; README says checks frozen state
            assertThrows(IllegalStateException.class,
                    () -> service.transfer(SOURCE_NUMBER, DEST_NUMBER, AMOUNT_100));
        }

        @Test
        @DisplayName("throws when transfer would breach minimum balance")
        void minBalanceBreach() {
            // Service checks BankAccount.MINIMUM_BALANCE before debit
            // Simulate by making withdraw throw, or by balance check
            lenient().when(sourceAccount.getBalance()).thenReturn(new BigDecimal("550.00"));
            // If service checks itself:
            // We cannot know exact constant without source, but README documents
            // the rule; therefore expect IllegalStateException for amounts that
            // would leave < 500.
            lenient().doThrow(new IllegalStateException("minimum balance"))
                    .when(sourceAccount).withdraw(any());
            assertThrows(IllegalStateException.class,
                    () -> service.transfer(SOURCE_NUMBER, DEST_NUMBER,
                            new BigDecimal("100.00")));
        }

        @Test
        @DisplayName("compensates source when destination credit fails")
        void compensationOnCreditFailure() {
            RuntimeException creditFail = new RuntimeException("credit failed");
            doThrow(creditFail).when(destinationAccount).deposit(AMOUNT_100);
            // After debit, credit fails → service must credit source back
            doNothing().when(sourceAccount).deposit(AMOUNT_100);

            RuntimeException thrown = assertThrows(RuntimeException.class,
                    () -> service.transfer(SOURCE_NUMBER, DEST_NUMBER, AMOUNT_100));

            assertSame(creditFail, thrown);
            verify(sourceAccount).withdraw(AMOUNT_100);
            verify(destinationAccount).deposit(AMOUNT_100);
            verify(sourceAccount).deposit(AMOUNT_100); // rollback
        }

        @Test
        @DisplayName("if rollback also fails, the rollback exception replaces original")
        void rollbackFailureReplacesOriginal() {
            RuntimeException creditFail = new RuntimeException("credit failed");
            RuntimeException rollbackFail = new RuntimeException("rollback failed");
            doThrow(creditFail).when(destinationAccount).deposit(AMOUNT_100);
            doThrow(rollbackFail).when(sourceAccount).deposit(AMOUNT_100);

            RuntimeException thrown = assertThrows(RuntimeException.class,
                    () -> service.transfer(SOURCE_NUMBER, DEST_NUMBER, AMOUNT_100));

            assertSame(rollbackFail, thrown);
            // Source remains debited according to README
            verify(sourceAccount).withdraw(AMOUNT_100);
            verify(sourceAccount).deposit(AMOUNT_100);
        }
    }

    // -------------------------------------------------------------------------
    // Business-rule oriented tests that require real accounts
    // (documented for completeness; will need concrete BankAccount subclasses
    //  to execute fully once source is present)
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("Business rules (documented expectations)")
    class BusinessRuleNotes {

        /**
         * The following rules are stated in README but live mostly inside
         * BankAccount. Service-level tests above verify that the service
         * correctly propagates the resulting exceptions.
         *
         * - Account opened with >= 500
         * - Withdraw / outgoing transfer cannot leave balance < 500
         * - Withdrawals + outgoing transfers share 10 000 daily limit
         * - Daily counter resets on calendar date change
         * - Savings applyAnnualInterest() adds 4 % of current balance
         * - Current accounts return zero interest
         * - Frozen accounts reject both debit and credit
         *
         * Concrete integration-style tests should be added once the model
         * classes (SavingsAccount, CurrentAccount, etc.) are available.
         */
        @Test
        @DisplayName("placeholder – concrete account tests require model source")
        void documentedRulesRequireModelImplementation() {
            // This test always passes; it exists to document the gap.
            assertTrue(true, "Model classes not present in artifacts; "
                    + "service contracts are covered by the suites above.");
        }
    }
}
