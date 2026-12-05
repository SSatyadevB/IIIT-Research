package vnrvjiet.research.checker.claude.banking;

import vnrvjiet.research.maker.chatgpt.banking.model.BankAccount;
import vnrvjiet.research.maker.chatgpt.banking.service.BankingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for BankingService. BankAccount is mocked, so these tests cover
 * the service's own logic, not the account rules (daily limit, interest, etc.).
 */
class BankingServiceTest {

    private static final BigDecimal AMOUNT = new BigDecimal("100.00");
    private static final BigDecimal BALANCE = new BigDecimal("2000.00");

    private BankingService service;
    private BankAccount source;
    private BankAccount target;

    @BeforeEach
    void setUp() {
        service = new BankingService();
        source = account("SRC", BALANCE);
        target = account("DST", BALANCE);
    }

    private static BankAccount account(String number, BigDecimal balance) {
        BankAccount account = mock(BankAccount.class);
        when(account.getAccountNumber()).thenReturn(number);
        when(account.getBalance()).thenReturn(balance);
        when(account.isFrozen()).thenReturn(false);
        return account;
    }

    private void registerBoth() {
        service.addAccount(source);
        service.addAccount(target);
    }

    private void assertNoMoneyMoved() {
        verify(source, never()).withdraw(any());
        verify(source, never()).deposit(any());
        verify(target, never()).withdraw(any());
        verify(target, never()).deposit(any());
    }

    @Nested
    @DisplayName("addAccount")
    class AddAccount {

        @Test
        void registersAccount() {
            service.addAccount(source);

            assertSame(source, service.findAccount("SRC"));
        }

        @Test
        void registersSeveralAccounts() {
            registerBoth();

            assertSame(source, service.findAccount("SRC"));
            assertSame(target, service.findAccount("DST"));
        }

        @Test
        void rejectsNull() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.addAccount(null));

            assertEquals("Account is required", ex.getMessage());
        }

        @Test
        void rejectsDuplicateNumberAndKeepsOriginal() {
            service.addAccount(source);
            BankAccount duplicate = account("SRC", BALANCE);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.addAccount(duplicate));

            assertEquals("Account number already exists", ex.getMessage());
            assertSame(source, service.findAccount("SRC"));
        }

        @Test
        @DisplayName("null account number throws NullPointerException (not documented)")
        void nullAccountNumberThrowsNpe() {
            BankAccount unnamed = account(null, BALANCE);

            assertThrows(NullPointerException.class, () -> service.addAccount(unnamed));
        }
    }

    @Nested
    @DisplayName("findAccount")
    class FindAccount {

        @ParameterizedTest
        @ValueSource(strings = {"UNKNOWN", "", "src"})
        void rejectsUnknownNumber(String number) {
            service.addAccount(source);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.findAccount(number));

            assertEquals("Account not found: " + number, ex.getMessage());
        }

        @Test
        @DisplayName("null throws NullPointerException (Javadoc implies IllegalArgumentException)")
        void nullNumberThrowsNpe() {
            assertThrows(NullPointerException.class, () -> service.findAccount(null));
        }
    }

    @Nested
    @DisplayName("deposit")
    class Deposit {

        @Test
        void delegatesToAccount() {
            service.addAccount(source);

            service.deposit("SRC", AMOUNT);

            verify(source).deposit(AMOUNT);
        }

        @Test
        void rejectsUnknownAccount() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.deposit("UNKNOWN", AMOUNT));
        }

        @Test
        void propagatesInvalidAmount() {
            service.addAccount(source);
            IllegalArgumentException failure = new IllegalArgumentException("invalid");
            doThrow(failure).when(source).deposit(BigDecimal.ZERO);

            assertSame(failure, assertThrows(IllegalArgumentException.class,
                    () -> service.deposit("SRC", BigDecimal.ZERO)));
        }

        @Test
        void propagatesAccountRestriction() {
            service.addAccount(source);
            IllegalStateException failure = new IllegalStateException("frozen");
            doThrow(failure).when(source).deposit(AMOUNT);

            assertSame(failure, assertThrows(IllegalStateException.class,
                    () -> service.deposit("SRC", AMOUNT)));
        }
    }

    @Nested
    @DisplayName("withdraw")
    class Withdraw {

        @Test
        void delegatesToAccount() {
            service.addAccount(source);

            service.withdraw("SRC", AMOUNT);

            verify(source).withdraw(AMOUNT);
        }

        @Test
        void rejectsUnknownAccount() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.withdraw("UNKNOWN", AMOUNT));
        }

        @Test
        void propagatesInvalidAmount() {
            service.addAccount(source);
            IllegalArgumentException failure = new IllegalArgumentException("invalid");
            doThrow(failure).when(source).withdraw(BigDecimal.ZERO);

            assertSame(failure, assertThrows(IllegalArgumentException.class,
                    () -> service.withdraw("SRC", BigDecimal.ZERO)));
        }

        @Test
        void propagatesAccountRestriction() {
            service.addAccount(source);
            IllegalStateException failure = new IllegalStateException("limit");
            doThrow(failure).when(source).withdraw(AMOUNT);

            assertSame(failure, assertThrows(IllegalStateException.class,
                    () -> service.withdraw("SRC", AMOUNT)));
        }
    }

    @Nested
    @DisplayName("transfer")
    class Transfer {

        @Test
        void debitsSourceThenCreditsDestination() {
            registerBoth();

            service.transfer("SRC", "DST", AMOUNT);

            InOrder order = inOrder(source, target);
            order.verify(source).withdraw(AMOUNT);
            order.verify(target).deposit(AMOUNT);
            verify(source, never()).deposit(any());
        }

        @Test
        void minimumBalanceIs500() {
            assertEquals(0, BankAccount.MINIMUM_BALANCE.compareTo(new BigDecimal("500")));
        }

        @Test
        void allowsLeavingExactlyMinimumBalance() {
            registerBoth();
            when(source.getBalance()).thenReturn(BankAccount.MINIMUM_BALANCE.add(AMOUNT));

            service.transfer("SRC", "DST", AMOUNT);

            verify(source).withdraw(AMOUNT);
            verify(target).deposit(AMOUNT);
        }

        @Test
        void rejectsOnePaisaBelowMinimumBalance() {
            registerBoth();
            when(source.getBalance()).thenReturn(
                    BankAccount.MINIMUM_BALANCE.add(AMOUNT).subtract(new BigDecimal("0.01")));

            assertThrows(IllegalStateException.class,
                    () -> service.transfer("SRC", "DST", AMOUNT));

            assertNoMoneyMoved();
        }

        @Test
        void rejectsAmountAboveBalance() {
            registerBoth();

            assertThrows(IllegalStateException.class,
                    () -> service.transfer("SRC", "DST", BALANCE.add(BigDecimal.ONE)));

            assertNoMoneyMoved();
        }

        @ParameterizedTest
        @CsvSource(value = {"NULL,DST", "SRC,NULL", "NULL,NULL", "SRC,SRC"}, nullValues = "NULL")
        void rejectsNullOrIdenticalNumbers(String from, String to) {
            registerBoth();

            assertThrows(IllegalArgumentException.class,
                    () -> service.transfer(from, to, AMOUNT));

            assertNoMoneyMoved();
        }

        @ParameterizedTest
        @CsvSource({"UNKNOWN,DST", "SRC,UNKNOWN"})
        void rejectsUnknownAccount(String from, String to) {
            registerBoth();

            assertThrows(IllegalArgumentException.class,
                    () -> service.transfer(from, to, AMOUNT));

            assertNoMoneyMoved();
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"0", "0.00", "-0.01", "-100"})
        void rejectsInvalidAmount(BigDecimal amount) {
            registerBoth();

            assertThrows(IllegalArgumentException.class,
                    () -> service.transfer("SRC", "DST", amount));

            assertNoMoneyMoved();
        }

        @Test
        void rejectsFrozenSource() {
            registerBoth();
            when(source.isFrozen()).thenReturn(true);

            assertThrows(IllegalStateException.class,
                    () -> service.transfer("SRC", "DST", AMOUNT));

            assertNoMoneyMoved();
        }

        @Test
        void rejectsFrozenDestination() {
            registerBoth();
            when(target.isFrozen()).thenReturn(true);

            assertThrows(IllegalStateException.class,
                    () -> service.transfer("SRC", "DST", AMOUNT));

            assertNoMoneyMoved();
        }

        @Test
        void doesNotCreditDestinationWhenDebitFails() {
            registerBoth();
            IllegalStateException failure = new IllegalStateException("daily limit");
            doThrow(failure).when(source).withdraw(AMOUNT);

            assertSame(failure, assertThrows(IllegalStateException.class,
                    () -> service.transfer("SRC", "DST", AMOUNT)));

            verify(target, never()).deposit(any());
            verify(source, never()).deposit(any());
        }

        @Test
        void restoresSourceWhenCreditFails() {
            registerBoth();
            RuntimeException failure = new RuntimeException("credit failed");
            doThrow(failure).when(target).deposit(AMOUNT);

            assertSame(failure, assertThrows(RuntimeException.class,
                    () -> service.transfer("SRC", "DST", AMOUNT)));

            InOrder order = inOrder(source, target);
            order.verify(source).withdraw(AMOUNT);
            order.verify(target).deposit(AMOUNT);
            order.verify(source).deposit(AMOUNT);
        }

        @Test
        @DisplayName("failed rollback hides the original credit error (current behaviour)")
        void failedRollbackReplacesOriginalException() {
            registerBoth();
            RuntimeException creditFailure = new RuntimeException("credit failed");
            RuntimeException rollbackFailure = new RuntimeException("rollback failed");
            doThrow(creditFailure).when(target).deposit(AMOUNT);
            doThrow(rollbackFailure).when(source).deposit(AMOUNT);

            RuntimeException thrown = assertThrows(RuntimeException.class,
                    () -> service.transfer("SRC", "DST", AMOUNT));

            assertSame(rollbackFailure, thrown);
            assertEquals(0, thrown.getSuppressed().length);
        }

        @Test
        @Timeout(10)
        void concurrentTransfersNeverBreachMinimumBalance() throws Exception {
            AtomicReference<BigDecimal> balance = new AtomicReference<>(
                    BankAccount.MINIMUM_BALANCE.add(AMOUNT.multiply(BigDecimal.valueOf(5))));
            when(source.getBalance()).thenAnswer(call -> balance.get());
            doAnswer(call -> {
                BigDecimal amount = call.getArgument(0);
                balance.updateAndGet(current -> current.subtract(amount));
                return null;
            }).when(source).withdraw(any());
            registerBoth();

            Callable<Boolean> task = () -> {
                try {
                    service.transfer("SRC", "DST", AMOUNT);
                    return true;
                } catch (IllegalStateException rejected) {
                    return false;
                }
            };
            List<Callable<Boolean>> tasks = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                tasks.add(task);
            }

            ExecutorService pool = Executors.newFixedThreadPool(8);
            int succeeded = 0;
            try {
                for (Future<Boolean> result : pool.invokeAll(tasks)) {
                    if (result.get()) {
                        succeeded++;
                    }
                }
            } finally {
                pool.shutdownNow();
            }

            assertEquals(5, succeeded);
            assertEquals(0, balance.get().compareTo(BankAccount.MINIMUM_BALANCE));
        }
    }
}
