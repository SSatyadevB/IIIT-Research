package vnrvjiet.research.maker.chatgpt.banking.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public abstract class BankAccount {
    public static final BigDecimal MINIMUM_BALANCE = new BigDecimal("500.00");
    public static final BigDecimal DAILY_WITHDRAWAL_LIMIT = new BigDecimal("10000.00");
    private final String accountNumber;
    private BigDecimal balance;
    private boolean frozen;
    private LocalDate withdrawalDate = LocalDate.now();
    private BigDecimal withdrawnToday = BigDecimal.ZERO;

    protected BankAccount(String accountNumber, BigDecimal openingBalance) {
        if (accountNumber == null || accountNumber.isBlank()) throw new IllegalArgumentException("Account number is required");
        if (openingBalance == null || openingBalance.compareTo(MINIMUM_BALANCE) < 0)
            throw new IllegalArgumentException("Opening balance must be at least ₹500");
        this.accountNumber = accountNumber;
        this.balance = openingBalance.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public String getAccountNumber() { return accountNumber; }
    public synchronized BigDecimal getBalance() { return balance; }
    public synchronized boolean isFrozen() { return frozen; }
    public synchronized void setFrozen(boolean frozen) { this.frozen = frozen; }

    public synchronized void deposit(BigDecimal amount) {
        validatePositive(amount);
        ensureActive();
        balance = balance.add(amount).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public synchronized void withdraw(BigDecimal amount) {
        validatePositive(amount);
        ensureActive();
        resetDailyCounterIfNeeded();
        if (withdrawnToday.add(amount).compareTo(DAILY_WITHDRAWAL_LIMIT) > 0)
            throw new IllegalStateException("Daily withdrawal limit exceeded");
        if (balance.subtract(amount).compareTo(MINIMUM_BALANCE) < 0)
            throw new IllegalStateException("Minimum balance of ₹500 must be maintained");
        balance = balance.subtract(amount).setScale(2, java.math.RoundingMode.HALF_UP);
        withdrawnToday = withdrawnToday.add(amount);
    }

    protected synchronized void creditInterest(BigDecimal amount) {
        ensureActive();
        balance = balance.add(amount).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public abstract BigDecimal calculateAnnualInterest();

    protected static void validatePositive(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0)
            throw new IllegalArgumentException("Amount must be greater than zero");
    }
    protected void ensureActive() {
        if (frozen) throw new IllegalStateException("Account is frozen");
    }
    private void resetDailyCounterIfNeeded() {
        LocalDate today = LocalDate.now();
        if (!today.equals(withdrawalDate)) { withdrawalDate = today; withdrawnToday = BigDecimal.ZERO; }
    }
}
