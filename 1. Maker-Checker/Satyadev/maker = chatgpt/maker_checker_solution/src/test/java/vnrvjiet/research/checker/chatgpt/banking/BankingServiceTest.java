package vnrvjiet.research.checker.chatgpt.banking;

import vnrvjiet.research.maker.chatgpt.banking.model.CurrentAccount;
import vnrvjiet.research.maker.chatgpt.banking.model.SavingsAccount;
import vnrvjiet.research.maker.chatgpt.banking.service.BankingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class BankingServiceTest {
    private BankingService bank;
    private SavingsAccount savings;
    private CurrentAccount current;
    private static BigDecimal money(String value) { return new BigDecimal(value); }

    @BeforeEach void setUp() {
        bank = new BankingService();
        savings = new SavingsAccount("S1", money("5000"));
        current = new CurrentAccount("C1", money("3000"));
        bank.addAccount(savings); bank.addAccount(current);
    }

    @Test void depositIncreasesBalance() {
        bank.deposit("S1", money("250"));
        assertEquals(money("5250.00"), savings.getBalance());
    }
    @Test void withdrawWithinRules() {
        bank.withdraw("S1", money("1000"));
        assertEquals(money("4000.00"), savings.getBalance());
    }
    @Test void minimumBalanceIsEnforced() {
        assertThrows(IllegalStateException.class, () -> bank.withdraw("S1", money("4501")));
        assertEquals(money("5000.00"), savings.getBalance());
    }
    @Test void dailyWithdrawalLimitIsEnforced() {
        bank.withdraw("S1", money("9000"));
        assertThrows(IllegalStateException.class, () -> bank.withdraw("S1", money("1001")));
    }
    @Test void frozenAccountRejectsDepositAndWithdrawal() {
        savings.setFrozen(true);
        assertThrows(IllegalStateException.class, () -> bank.deposit("S1", money("10")));
        assertThrows(IllegalStateException.class, () -> bank.withdraw("S1", money("10")));
    }
    @Test void successfulTransferMovesFunds() {
        bank.transfer("S1", "C1", money("1000"));
        assertEquals(money("4000.00"), savings.getBalance());
        assertEquals(money("4000.00"), current.getBalance());
    }
    @Test void failedTransferDoesNotPartiallyDebit() {
        current.setFrozen(true);
        assertThrows(IllegalStateException.class, () -> bank.transfer("S1", "C1", money("1000")));
        assertEquals(money("5000.00"), savings.getBalance());
        assertEquals(money("3000.00"), current.getBalance());
    }
    @Test void invalidAmountsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> bank.deposit("S1", money("0")));
        assertThrows(IllegalArgumentException.class, () -> bank.withdraw("S1", money("-1")));
    }
    @Test void savingsInterestIsFourPercent() {
        assertEquals(money("200.00"), savings.calculateAnnualInterest());
        savings.applyAnnualInterest();
        assertEquals(money("5200.00"), savings.getBalance());
    }
    @Test void currentAccountEarnsNoInterest() {
        assertEquals(money("0.00"), current.calculateAnnualInterest());
    }
    @Test void duplicateAndUnknownAccountsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> bank.addAccount(new SavingsAccount("S1", money("500"))));
        assertThrows(IllegalArgumentException.class, () -> bank.findAccount("missing"));
    }
    @Test void transferToSameAccountIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> bank.transfer("S1", "S1", money("100")));
    }
    @Test void openingBalanceMustMeetMinimum() {
        assertThrows(IllegalArgumentException.class, () -> new SavingsAccount("S2", money("499.99")));
    }
}
