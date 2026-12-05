package vnrvjiet.research.maker.chatgpt.banking.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class SavingsAccount extends BankAccount {
    private static final BigDecimal ANNUAL_RATE = new BigDecimal("0.04");
    public SavingsAccount(String number, BigDecimal openingBalance) { super(number, openingBalance); }

    @Override public synchronized BigDecimal calculateAnnualInterest() {
        return getBalance().multiply(ANNUAL_RATE).setScale(2, RoundingMode.HALF_UP);
    }

    public synchronized void applyAnnualInterest() {
        creditInterest(calculateAnnualInterest());
    }
}
