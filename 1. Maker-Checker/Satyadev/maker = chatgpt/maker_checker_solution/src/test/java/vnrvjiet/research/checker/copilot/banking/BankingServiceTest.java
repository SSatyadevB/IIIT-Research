package vnrvjiet.research.checker.copilot.banking;

import vnrvjiet.research.maker.chatgpt.banking.model.BankAccount;
import vnrvjiet.research.maker.chatgpt.banking.service.BankingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BankingServiceTest {

    private BankingService service;

    @BeforeEach
    void setUp() {
        service = new BankingService();
    }

    private BankAccount account(
            String number,
            BigDecimal balance,
            boolean frozen) {

        BankAccount account = mock(BankAccount.class);

        when(account.getAccountNumber()).thenReturn(number);
        when(account.getBalance()).thenReturn(balance);
        when(account.isFrozen()).thenReturn(frozen);

        return account;
    }

    @Test
    @DisplayName("addAccount should register account")
    void addAccountSuccess() {
        BankAccount account =
                account("A1", new BigDecimal("1000"), false);

        service.addAccount(account);

        assertSame(account, service.findAccount("A1"));
    }

    @Test
    @DisplayName("addAccount should reject duplicate account numbers")
    void addAccountDuplicate() {
        BankAccount first =
                account("A1", new BigDecimal("1000"), false);

        BankAccount second =
                account("A1", new BigDecimal("5000"), false);

        service.addAccount(first);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.addAccount(second));
    }

    @Test
    void findAccountNotFound() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.findAccount("UNKNOWN"));
    }

    @Test
    void depositDelegatesToAccount() {
        BankAccount account =
                account("A1", new BigDecimal("1000"), false);

        service.addAccount(account);

        BigDecimal amount = new BigDecimal("200");

        service.deposit("A1", amount);

        verify(account).deposit(amount);
    }

    @Test
    void withdrawDelegatesToAccount() {
        BankAccount account =
                account("A1", new BigDecimal("2000"), false);

        service.addAccount(account);

        BigDecimal amount = new BigDecimal("100");

        service.withdraw("A1", amount);

        verify(account).withdraw(amount);
    }

    @Test
    void depositUnknownAccount() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.deposit(
                        "missing",
                        BigDecimal.TEN));
    }

    @Test
    void withdrawUnknownAccount() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.withdraw(
                        "missing",
                        BigDecimal.TEN));
    }

    @Test
    void transferSuccess() {

        BankAccount source =
                account("A1",
                        new BigDecimal("5000"),
                        false);

        BankAccount target =
                account("A2",
                        new BigDecimal("1000"),
                        false);

        service.addAccount(source);
        service.addAccount(target);

        BigDecimal amount = new BigDecimal("300");

        service.transfer("A1", "A2", amount);

        verify(source).withdraw(amount);
        verify(target).deposit(amount);
    }

    @Test
    void transferRejectsSameAccount() {

        IllegalArgumentException ex =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> service.transfer(
                                "A1",
                                "A1",
                                BigDecimal.ONE));

        assertNotNull(ex);
    }

    @Test
    void transferRejectsFrozenSource() {

        BankAccount source =
                account("A1",
                        new BigDecimal("5000"),
                        true);

        BankAccount target =
                account("A2",
                        new BigDecimal("1000"),
                        false);

        service.addAccount(source);
        service.addAccount(target);

        assertThrows(
                IllegalStateException.class,
                () -> service.transfer(
                        "A1",
                        "A2",
                        BigDecimal.TEN));

        verify(source, never()).withdraw(any());
        verify(target, never()).deposit(any());
    }

    @Test
    void transferRejectsFrozenDestination() {

        BankAccount source =
                account("A1",
                        new BigDecimal("5000"),
                        false);

        BankAccount target =
                account("A2",
                        new BigDecimal("5000"),
                        true);

        service.addAccount(source);
        service.addAccount(target);

        assertThrows(
                IllegalStateException.class,
                () -> service.transfer(
                        "A1",
                        "A2",
                        BigDecimal.TEN));

        verify(source, never()).withdraw(any());
    }

    @Test
    void transferRejectsMinimumBalanceBreach() {

        BankAccount source =
                account("A1",
                        new BigDecimal("600"),
                        false);

        BankAccount target =
                account("A2",
                        new BigDecimal("2000"),
                        false);

        service.addAccount(source);
        service.addAccount(target);

        assertThrows(
                IllegalStateException.class,
                () -> service.transfer(
                        "A1",
                        "A2",
                        new BigDecimal("200")));

        verify(source, never()).withdraw(any());
    }

    @Test
    @DisplayName("Rollback source account when destination credit fails")
    void transferRollbackWhenDestinationDepositFails() {

        BankAccount source =
                account("A1",
                        new BigDecimal("5000"),
                        false);

        BankAccount target =
                account("A2",
                        new BigDecimal("5000"),
                        false);

        doThrow(new RuntimeException("credit failure"))
                .when(target)
                .deposit(any());

        service.addAccount(source);
        service.addAccount(target);

        RuntimeException ex =
                assertThrows(
                        RuntimeException.class,
                        () -> service.transfer(
                                "A1",
                                "A2",
                                BigDecimal.TEN));

        assertEquals(
                "credit failure",
                ex.getMessage());

        verify(source).withdraw(BigDecimal.TEN);

        verify(target).deposit(BigDecimal.TEN);

        // rollback
        verify(source, times(1))
                .deposit(BigDecimal.TEN);
    }

    @Test
    @DisplayName("Rollback failure replaces original exception")
    void transferRollbackFailureOverridesOriginalException() {

        BankAccount source =
                account("A1",
                        new BigDecimal("5000"),
                        false);

        BankAccount target =
                account("A2",
                        new BigDecimal("5000"),
                        false);

        doThrow(new RuntimeException("credit failed"))
                .when(target)
                .deposit(BigDecimal.TEN);

        doThrow(new RuntimeException("rollback failed"))
                .when(source)
                .deposit(BigDecimal.TEN);

        service.addAccount(source);
        service.addAccount(target);

        RuntimeException ex =
                assertThrows(
                        RuntimeException.class,
                        () -> service.transfer(
                                "A1",
                                "A2",
                                BigDecimal.TEN));

        assertEquals(
                "rollback failed",
                ex.getMessage());
    }

    @Test
    void transferUnknownSource() {

        BankAccount target =
                account("A2",
                        new BigDecimal("1000"),
                        false);

        service.addAccount(target);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.transfer(
                        "missing",
                        "A2",
                        BigDecimal.ONE));
    }

    @Test
    void transferUnknownDestination() {

        BankAccount source =
                account("A1",
                        new BigDecimal("1000"),
                        false);

        service.addAccount(source);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.transfer(
                        "A1",
                        "missing",
                        BigDecimal.ONE));
    }

    @Test
    void transferNullAmount() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.transfer(
                        "A1",
                        "A2",
                        null));
    }

    @Test
    void transferZeroAmount() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.transfer(
                        "A1",
                        "A2",
                        BigDecimal.ZERO));
    }

    @Test
    void transferNegativeAmount() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.transfer(
                        "A1",
                        "A2",
                        new BigDecimal("-1")));
    }

    @Test
    void transferDoesNotTouchDestinationWhenWithdrawFails() {

        BankAccount source =
                account("A1",
                        new BigDecimal("5000"),
                        false);

        BankAccount target =
                account("A2",
                        new BigDecimal("5000"),
                        false);

        doThrow(new IllegalStateException("withdraw failed"))
                .when(source)
                .withdraw(BigDecimal.TEN);

        service.addAccount(source);
        service.addAccount(target);

        assertThrows(
                IllegalStateException.class,
                () -> service.transfer(
                        "A1",
                        "A2",
                        BigDecimal.TEN));

        verify(target, never())
                .deposit(any());
    }
}