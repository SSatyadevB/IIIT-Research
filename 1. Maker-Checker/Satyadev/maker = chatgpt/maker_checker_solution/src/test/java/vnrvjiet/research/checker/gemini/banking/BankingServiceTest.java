package vnrvjiet.research.checker.gemini.banking;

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
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Comprehensive JUnit 5 test suite for {@link BankingService}.
 *
 * <p>Note on Source Code Visibility: Only {@code README.md} was provided in the workspace
 * (concrete {@code BankAccount} subclasses such as Savings/Current account constructors,
 * freeze/unfreeze methods, and {@code applyAnnualInterest()} full signatures are not present
 * in the workspace). Therefore, {@link BankAccount} collaborators are mocked using Mockito
 * strictly against the documented contract in {@code README.md}:
 * {@code getAccountNumber()}, {@code getBalance()}, {@code isFrozen()},
 * {@code deposit(BigDecimal)}, {@code withdraw(BigDecimal)}, and {@code MINIMUM_BALANCE}.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BankingService Unit & Interaction Tests")
class BankingServiceTest {

    private BankingService bankingService;

    @Mock
    private BankAccount sourceAccount;

    @Mock
    private BankAccount destinationAccount;

    @BeforeEach
    void setUp() {
        bankingService = new BankingService();
    }

    // =========================================================================
    // 1. Account Registration & Lookup (addAccount / findAccount)
    // =========================================================================
    @Nested
    @DisplayName("Account Registration & Lookup")
    class AccountRegistrationAndLookupTests {

        @Test
        @DisplayName("Should register and retrieve valid account successfully")
        void shouldRegisterAndRetrieveValidAccount() {
            when(sourceAccount.getAccountNumber()).thenReturn("ACC-1001");

            bankingService.addAccount(sourceAccount);
            BankAccount retrieved = bankingService.findAccount("ACC-1001");

            assertSame(sourceAccount, retrieved, "Retrieved account should match registered instance");
        }

        @Test
        @DisplayName("Should register multiple distinct accounts independently")
        void shouldRegisterMultipleDistinctAccounts() {
            when(sourceAccount.getAccountNumber()).thenReturn("ACC-1001");
            when(destinationAccount.getAccountNumber()).thenReturn("ACC-1002");

            bankingService.addAccount(sourceAccount);
            bankingService.addAccount(destinationAccount);

            assertSame(sourceAccount, bankingService.findAccount("ACC-1001"));
            assertSame(destinationAccount, bankingService.findAccount("ACC-1002"));
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when adding null account")
        void shouldThrowWhenAddingNullAccount() {
            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.addAccount(null),
                    "Adding a null BankAccount must throw IllegalArgumentException");
        }

        @Test
        @DisplayName("Should throw NullPointerException when adding account with null account number")
        void shouldThrowWhenAddingAccountWithNullNumber() {
            when(sourceAccount.getAccountNumber()).thenReturn(null);

            assertThrows(NullPointerException.class,
                    () -> bankingService.addAccount(sourceAccount),
                    "Account with null account number must throw NullPointerException");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when adding duplicate account number")
        void shouldThrowWhenAddingDuplicateAccountNumber() {
            when(sourceAccount.getAccountNumber()).thenReturn("ACC-1001");
            when(destinationAccount.getAccountNumber()).thenReturn("ACC-1001");

            bankingService.addAccount(sourceAccount);

            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.addAccount(destinationAccount),
                    "Duplicate account numbers must be rejected");
        }

        @Test
        @DisplayName("Should throw NullPointerException when finding account with null number")
        void shouldThrowWhenFindingNullAccountNumber() {
            assertThrows(NullPointerException.class,
                    () -> bankingService.findAccount(null),
                    "Finding with null account number must throw NullPointerException");
        }

        //@ParameterizedTest(name = "Account number "{0}" should not be found in empty registry")
        @ParameterizedTest(name = "Account number {0} should not be found in empty registry")
        @ValueSource(strings = {"", "   ", "UNKNOWN-999"})
        @DisplayName("Should throw IllegalArgumentException when account is not found")
        void shouldThrowWhenAccountNotFound(String nonExistentNumber) {
            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.findAccount(nonExistentNumber),
                    "Non-existent account lookup must throw IllegalArgumentException");
        }
    }

    // =========================================================================
    // 2. Deposit Operations (deposit)
    // =========================================================================
    @Nested
    @DisplayName("Deposit Operations")
    class DepositTests {

        @Test
        @DisplayName("Should delegate valid deposit to registered BankAccount")
        void shouldDelegateValidDeposit() {
            when(sourceAccount.getAccountNumber()).thenReturn("ACC-1001");
            bankingService.addAccount(sourceAccount);

            BigDecimal amount = new BigDecimal("1500.00");
            bankingService.deposit("ACC-1001", amount);

            verify(sourceAccount, times(1)).deposit(amount);
        }

        @Test
        @DisplayName("Should throw NullPointerException when depositing to null account number")
        void shouldThrowWhenDepositingToNullAccountNumber() {
            assertThrows(NullPointerException.class,
                    () -> bankingService.deposit(null, new BigDecimal("500.00")));
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when depositing to unregistered account")
        void shouldThrowWhenDepositingToUnregisteredAccount() {
            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.deposit("NON-EXISTENT", new BigDecimal("500.00")));
        }

        @ParameterizedTest(name = "Invalid deposit amount: {0}")
        @ValueSource(strings = {"0.00", "-0.01", "-500.00"})
        @DisplayName("Should propagate IllegalArgumentException for zero or negative deposit amounts")
        void shouldPropagateIllegalArgumentExceptionForInvalidAmounts(String invalidAmountStr) {
            when(sourceAccount.getAccountNumber()).thenReturn("ACC-1001");
            bankingService.addAccount(sourceAccount);

            BigDecimal invalidAmount = new BigDecimal(invalidAmountStr);
            doThrow(new IllegalArgumentException("Deposit amount must be positive"))
                    .when(sourceAccount).deposit(invalidAmount);

            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.deposit("ACC-1001", invalidAmount));
        }

        @Test
        @DisplayName("Should propagate IllegalArgumentException when deposit amount is null")
        void shouldPropagateIllegalArgumentExceptionForNullAmount() {
            when(sourceAccount.getAccountNumber()).thenReturn("ACC-1001");
            bankingService.addAccount(sourceAccount);

            doThrow(new IllegalArgumentException("Amount cannot be null"))
                    .when(sourceAccount).deposit(null);

            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.deposit("ACC-1001", null));
        }

        @Test
        @DisplayName("Should propagate IllegalStateException when depositing into frozen account")
        void shouldPropagateIllegalStateExceptionWhenAccountFrozen() {
            when(sourceAccount.getAccountNumber()).thenReturn("ACC-1001");
            bankingService.addAccount(sourceAccount);

            BigDecimal amount = new BigDecimal("500.00");
            doThrow(new IllegalStateException("Account is frozen"))
                    .when(sourceAccount).deposit(amount);

            assertThrows(IllegalStateException.class,
                    () -> bankingService.deposit("ACC-1001", amount));
        }
    }

    // =========================================================================
    // 3. Withdrawal Operations (withdraw)
    // =========================================================================
    @Nested
    @DisplayName("Withdrawal Operations")
    class WithdrawalTests {

        @Test
        @DisplayName("Should delegate valid withdrawal to registered BankAccount")
        void shouldDelegateValidWithdrawal() {
            when(sourceAccount.getAccountNumber()).thenReturn("ACC-1001");
            bankingService.addAccount(sourceAccount);

            BigDecimal amount = new BigDecimal("2500.00");
            bankingService.withdraw("ACC-1001", amount);

            verify(sourceAccount, times(1)).withdraw(amount);
        }

        @Test
        @DisplayName("Should allow withdrawal up to daily limit boundary (10,000)")
        void shouldAllowWithdrawalAtDailyLimitBoundary() {
            when(sourceAccount.getAccountNumber()).thenReturn("ACC-1001");
            bankingService.addAccount(sourceAccount);

            BigDecimal maxDailyLimit = new BigDecimal("10000.00");
            bankingService.withdraw("ACC-1001", maxDailyLimit);

            verify(sourceAccount, times(1)).withdraw(maxDailyLimit);
        }

        @Test
        @DisplayName("Should throw NullPointerException when withdrawing from null account number")
        void shouldThrowWhenWithdrawingFromNullAccountNumber() {
            assertThrows(NullPointerException.class,
                    () -> bankingService.withdraw(null, new BigDecimal("500.00")));
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when withdrawing from unregistered account")
        void shouldThrowWhenWithdrawingFromUnregisteredAccount() {
            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.withdraw("NON-EXISTENT", new BigDecimal("500.00")));
        }

        @ParameterizedTest(name = "Invalid withdrawal amount: {0}")
        @ValueSource(strings = {"0.00", "-1.00", "-1000.00"})
        @DisplayName("Should propagate IllegalArgumentException for non-positive withdrawal amounts")
        void shouldPropagateIllegalArgumentExceptionForNonPositiveAmount(String invalidAmountStr) {
            when(sourceAccount.getAccountNumber()).thenReturn("ACC-1001");
            bankingService.addAccount(sourceAccount);

            BigDecimal invalidAmount = new BigDecimal(invalidAmountStr);
            doThrow(new IllegalArgumentException("Withdrawal amount must be positive"))
                    .when(sourceAccount).withdraw(invalidAmount);

            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.withdraw("ACC-1001", invalidAmount));
        }

        @Test
        @DisplayName("Should propagate IllegalStateException on minimum balance breach, daily limit breach, or frozen state")
        void shouldPropagateIllegalStateExceptionOnBusinessRuleViolation() {
            when(sourceAccount.getAccountNumber()).thenReturn("ACC-1001");
            bankingService.addAccount(sourceAccount);

            BigDecimal amount = new BigDecimal("10000.01");
            doThrow(new IllegalStateException("Daily withdrawal limit exceeded or minimum balance breached"))
                    .when(sourceAccount).withdraw(amount);

            assertThrows(IllegalStateException.class,
                    () -> bankingService.withdraw("ACC-1001", amount));
        }
    }

    // =========================================================================
    // 4. Fund Transfer Operations & Rollback Semantics (transfer)
    // =========================================================================
    @Nested
    @DisplayName("Fund Transfer & Rollback Operations")
    class TransferTests {

        @BeforeEach
        void registerDefaultAccounts() {
            lenient().when(sourceAccount.getAccountNumber()).thenReturn("ACC-SRC");
            lenient().when(destinationAccount.getAccountNumber()).thenReturn("ACC-DST");
            bankingService.addAccount(sourceAccount);
            bankingService.addAccount(destinationAccount);
        }

        @Test
        @DisplayName("Normal Execution: Should debit source then credit destination in exact order")
        void shouldDebitSourceThenCreditDestinationOnValidTransfer() {
            when(sourceAccount.isFrozen()).thenReturn(false);
            when(destinationAccount.isFrozen()).thenReturn(false);
            when(sourceAccount.getBalance()).thenReturn(new BigDecimal("2000.00"));

            BigDecimal transferAmount = new BigDecimal("500.00");
            bankingService.transfer("ACC-SRC", "ACC-DST", transferAmount);

            InOrder inOrder = inOrder(sourceAccount, destinationAccount);
            inOrder.verify(sourceAccount).withdraw(transferAmount);
            inOrder.verify(destinationAccount).deposit(transferAmount);
        }

        @Test
        @DisplayName("Boundary Condition: Should succeed when remaining balance equals exact MINIMUM_BALANCE (500)")
        void shouldSucceedWhenRemainingBalanceEqualsMinimumBalance() {
            BigDecimal minBalance = BankAccount.MINIMUM_BALANCE != null
                    ? BankAccount.MINIMUM_BALANCE
                    : new BigDecimal("500.00");

            when(sourceAccount.isFrozen()).thenReturn(false);
            when(destinationAccount.isFrozen()).thenReturn(false);
            when(sourceAccount.getBalance()).thenReturn(minBalance.add(new BigDecimal("250.00")));

            BigDecimal transferAmount = new BigDecimal("250.00");
            assertDoesNotThrow(() -> bankingService.transfer("ACC-SRC", "ACC-DST", transferAmount));

            verify(sourceAccount).withdraw(transferAmount);
            verify(destinationAccount).deposit(transferAmount);
        }

        @Test
        @DisplayName("Boundary Condition: Should succeed for smallest positive fractional transfer amount (0.01)")
        void shouldSucceedForMinimumPositiveTransferAmount() {
            when(sourceAccount.isFrozen()).thenReturn(false);
            when(destinationAccount.isFrozen()).thenReturn(false);
            when(sourceAccount.getBalance()).thenReturn(new BigDecimal("1000.00"));

            BigDecimal tinyAmount = new BigDecimal("0.01");
            assertDoesNotThrow(() -> bankingService.transfer("ACC-SRC", "ACC-DST", tinyAmount));

            verify(sourceAccount).withdraw(tinyAmount);
            verify(destinationAccount).deposit(tinyAmount);
        }

        @Test
        @DisplayName("Boundary Condition: Should throw IllegalStateException when transfer reduces balance by 0.01 below MINIMUM_BALANCE")
        void shouldThrowWhenTransferBreachesMinimumBalanceByOneCent() {
            BigDecimal minBalance = BankAccount.MINIMUM_BALANCE != null
                    ? BankAccount.MINIMUM_BALANCE
                    : new BigDecimal("500.00");

            when(sourceAccount.isFrozen()).thenReturn(false);
            when(destinationAccount.isFrozen()).thenReturn(false);
            when(sourceAccount.getBalance()).thenReturn(minBalance.add(new BigDecimal("100.00")));

            BigDecimal excessiveAmount = new BigDecimal("100.01");

            assertThrows(IllegalStateException.class,
                    () -> bankingService.transfer("ACC-SRC", "ACC-DST", excessiveAmount));

            verify(sourceAccount, never()).withdraw(any());
            verify(destinationAccount, never()).deposit(any());
        }

        @Test
        @DisplayName("Invalid Input: Should throw IllegalArgumentException when source or destination account number is null")
        void shouldThrowWhenAccountNumbersAreNull() {
            BigDecimal amount = new BigDecimal("100.00");

            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.transfer(null, "ACC-DST", amount));
            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.transfer("ACC-SRC", null, amount));

            verify(sourceAccount, never()).withdraw(any());
            verify(destinationAccount, never()).deposit(any());
        }

        @Test
        @DisplayName("Invalid Input: Should throw IllegalArgumentException when source and destination accounts are identical")
        void shouldThrowWhenTransferringToSameAccount() {
            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.transfer("ACC-SRC", "ACC-SRC", new BigDecimal("100.00")));

            verify(sourceAccount, never()).withdraw(any());
        }

        @Test
        @DisplayName("Invalid Input: Should throw IllegalArgumentException when source or destination account does not exist")
        void shouldThrowWhenEitherAccountNotFound() {
            BigDecimal amount = new BigDecimal("100.00");

            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.transfer("MISSING", "ACC-DST", amount));
            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.transfer("ACC-SRC", "MISSING", amount));

            verify(sourceAccount, never()).withdraw(any());
            verify(destinationAccount, never()).deposit(any());
        }

        @ParameterizedTest(name = "Invalid transfer amount: {0}")
        @NullAndEmptySource
        @ValueSource(strings = {"0", "0.00", "-0.01", "-250.00"})
        @DisplayName("Invalid Input: Should throw IllegalArgumentException when transfer amount is null, zero, or negative")
        void shouldThrowWhenTransferAmountIsNullOrNotPositive(String rawAmount) {
            BigDecimal invalidAmount = (rawAmount == null || rawAmount.isEmpty())
                    ? null
                    : new BigDecimal(rawAmount);

            assertThrows(IllegalArgumentException.class,
                    () -> bankingService.transfer("ACC-SRC", "ACC-DST", invalidAmount));

            verify(sourceAccount, never()).withdraw(any());
            verify(destinationAccount, never()).deposit(any());
        }

        @Test
        @DisplayName("Exceptional Scenario: Should throw IllegalStateException when source account is frozen")
        void shouldThrowWhenSourceAccountIsFrozen() {
            when(sourceAccount.isFrozen()).thenReturn(true);

            assertThrows(IllegalStateException.class,
                    () -> bankingService.transfer("ACC-SRC", "ACC-DST", new BigDecimal("100.00")));

            verify(sourceAccount, never()).withdraw(any());
            verify(destinationAccount, never()).deposit(any());
        }

        @Test
        @DisplayName("Exceptional Scenario: Should throw IllegalStateException when destination account is frozen")
        void shouldThrowWhenDestinationAccountIsFrozen() {
            when(sourceAccount.isFrozen()).thenReturn(false);
            when(destinationAccount.isFrozen()).thenReturn(true);

            assertThrows(IllegalStateException.class,
                    () -> bankingService.transfer("ACC-SRC", "ACC-DST", new BigDecimal("100.00")));

            verify(sourceAccount, never()).withdraw(any());
            verify(destinationAccount, never()).deposit(any());
        }

        @Test
        @DisplayName("Exceptional Scenario: Should propagate runtime exception from source debit without crediting destination")
        void shouldPropagateExceptionWhenSourceDebitFails() {
            when(sourceAccount.isFrozen()).thenReturn(false);
            when(destinationAccount.isFrozen()).thenReturn(false);
            when(sourceAccount.getBalance()).thenReturn(new BigDecimal("15000.00"));

            BigDecimal amount = new BigDecimal("10001.00");
            doThrow(new IllegalStateException("Daily withdrawal limit of 10,000 exceeded"))
                    .when(sourceAccount).withdraw(amount);

            IllegalStateException thrown = assertThrows(IllegalStateException.class,
                    () -> bankingService.transfer("ACC-SRC", "ACC-DST", amount));

            assertTrue(thrown.getMessage().contains("10,000"));
            verify(destinationAccount, never()).deposit(any());
            verify(sourceAccount, never()).deposit(any());
        }

        @Test
        @DisplayName("Compensating Rollback: Should refund source account and rethrow when destination credit fails")
        void shouldRollbackSourceDebitWhenDestinationCreditFails() {
            when(sourceAccount.isFrozen()).thenReturn(false);
            when(destinationAccount.isFrozen()).thenReturn(false);
            when(sourceAccount.getBalance()).thenReturn(new BigDecimal("3000.00"));

            BigDecimal amount = new BigDecimal("500.00");
            RuntimeException creditFailure = new IllegalStateException("Destination account credit rejected");
            doThrow(creditFailure).when(destinationAccount).deposit(amount);

            RuntimeException thrown = assertThrows(IllegalStateException.class,
                    () -> bankingService.transfer("ACC-SRC", "ACC-DST", amount));

            assertSame(creditFailure, thrown, "Original credit exception should be rethrown after rollback");

            InOrder inOrder = inOrder(sourceAccount, destinationAccount);
            inOrder.verify(sourceAccount).withdraw(amount);
            inOrder.verify(destinationAccount).deposit(amount);
            inOrder.verify(sourceAccount).deposit(amount);
        }

        @Test
        @DisplayName("Double-Fault Rollback: Should throw rollback exception when both destination credit and source refund fail")
        void shouldThrowRollbackExceptionWhenRollbackAlsoFails() {
            when(sourceAccount.isFrozen()).thenReturn(false);
            when(destinationAccount.isFrozen()).thenReturn(false);
            when(sourceAccount.getBalance()).thenReturn(new BigDecimal("3000.00"));

            BigDecimal amount = new BigDecimal("500.00");
            RuntimeException creditFailure = new IllegalStateException("Destination credit failed");
            RuntimeException rollbackFailure = new RuntimeException("Source frozen mid-transfer; rollback failed");

            doThrow(creditFailure).when(destinationAccount).deposit(amount);
            doThrow(rollbackFailure).when(sourceAccount).deposit(amount);

            RuntimeException thrown = assertThrows(RuntimeException.class,
                    () -> bankingService.transfer("ACC-SRC", "ACC-DST", amount));

            assertSame(rollbackFailure, thrown,
                    "Rollback exception must replace original credit exception per transfer specification");
        }
    }
}
