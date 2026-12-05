package vnrvjiet.research.maker.chatgpt.banking.model;

import java.math.BigDecimal;

public class CurrentAccount extends BankAccount {
    public CurrentAccount(String number, BigDecimal openingBalance) { super(number, openingBalance); }
    @Override public BigDecimal calculateAnnualInterest() { return BigDecimal.ZERO.setScale(2); }
}
