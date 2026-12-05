package vnrvjiet.research.maker.chatgpt.banking.app;

import vnrvjiet.research.maker.chatgpt.banking.model.SavingsAccount;
import vnrvjiet.research.maker.chatgpt.banking.model.CurrentAccount;
import vnrvjiet.research.maker.chatgpt.banking.service.BankingService;
import java.math.BigDecimal;

public class BankingApplication {
    public static void main(String[] args) {
        BankingService bank = new BankingService();
        bank.addAccount(new SavingsAccount("S1001", new BigDecimal("5000.00")));
        bank.addAccount(new CurrentAccount("C2001", new BigDecimal("8000.00")));
        bank.deposit("S1001", new BigDecimal("500.00"));
        bank.transfer("S1001", "C2001", new BigDecimal("1000.00"));
        bank.findAccount("S1001").calculateAnnualInterest();
        System.out.println("Savings balance: ₹" + bank.findAccount("S1001").getBalance());
        System.out.println("Current balance: ₹" + bank.findAccount("C2001").getBalance());
    }
}
