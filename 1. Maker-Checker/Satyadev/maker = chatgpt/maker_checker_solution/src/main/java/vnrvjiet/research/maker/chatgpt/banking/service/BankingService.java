
package vnrvjiet.research.maker.chatgpt.banking.service;

import vnrvjiet.research.maker.chatgpt.banking.model.BankAccount;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Provides banking services for managing bank accounts and performing
 * financial transactions.
 *
 * <p>This service maintains a collection of bank accounts and supports
 * the following operations:
 * <ul>
 *     <li>Registering new bank accounts.</li>
 *     <li>Finding an account using its account number.</li>
 *     <li>Depositing money into an account.</li>
 *     <li>Withdrawing money from an account.</li>
 *     <li>Transferring money between two accounts.</li>
 * </ul>
 *
 * <p>The service delegates account-specific validations, such as minimum
 * balance, withdrawal limits, and frozen-account restrictions, to
 * {@link BankAccount}.
 *
 * <p>A concurrent map is used to maintain the account registry.
 * Transfer operations are synchronized on this service instance to
 * prevent concurrent transfers through the same instance from
 * interfering with one another.
 *
 * @author Banking Application Team
 * @version 1.0
 * @see BankAccount
 */
public class BankingService {

    /**
     * Logger used to record the completion of banking operations.
     */
    private static final Logger LOGGER =
            Logger.getLogger(BankingService.class.getName());

    /**
     * Stores registered bank accounts, indexed by their account numbers.
     *
     * <p>ConcurrentHashMap provides thread-safe access to the account
     * registry.
     */
    private final Map<String, BankAccount> accounts =
            new ConcurrentHashMap<>();

    /**
     * Registers a new bank account with the banking service.
     *
     * <p>Account numbers must be unique. An account cannot be registered
     * if another account with the same account number already exists.
     *
     * @param account the bank account to register; must not be null
     *
     * @throws IllegalArgumentException if the account is null or an
     *         account with the same account number already exists
     */
    public void addAccount(BankAccount account) {
        if (account == null)
            throw new IllegalArgumentException("Account is required");

        if (accounts.putIfAbsent(account.getAccountNumber(), account) != null)
            throw new IllegalArgumentException("Account number already exists");
    }

    /**
     * Retrieves a registered bank account using its account number.
     *
     * @param accountNumber the unique account number of the account
     *
     * @return the corresponding {@link BankAccount} object
     *
     * @throws IllegalArgumentException if no account exists with the
     *         specified account number
     */
    public BankAccount findAccount(String accountNumber) {
        BankAccount account = accounts.get(accountNumber);

        if (account == null)
            throw new IllegalArgumentException(
                    "Account not found: " + accountNumber);

        return account;
    }

    /**
     * Deposits the specified amount into the given bank account.
     *
     * <p>The account's deposit method performs the necessary validations,
     * including checking whether the account is frozen and whether
     * the deposit amount is valid.
     *
     * @param accountNumber the account number into which money is deposited
     * @param amount the amount to deposit; must be greater than zero
     *
     * @throws IllegalArgumentException if the account does not exist or
     *         the deposit amount is invalid
     * @throws IllegalStateException if the account does not permit deposits
     */
    public void deposit(String accountNumber, BigDecimal amount) {
        findAccount(accountNumber).deposit(amount);

        LOGGER.info(() -> "Deposit completed for " + accountNumber);
    }

    /**
     * Withdraws the specified amount from the given bank account.
     *
     * <p>The account's withdrawal method performs the necessary validations,
     * including checking the available balance, minimum balance,
     * daily withdrawal limit, and frozen-account status.
     *
     * @param accountNumber the account number from which money is withdrawn
     * @param amount the amount to withdraw; must be greater than zero
     *
     * @throws IllegalArgumentException if the account does not exist or
     *         the withdrawal amount is invalid
     * @throws IllegalStateException if the withdrawal violates an
     *         account restriction or insufficient funds are available
     */
    public void withdraw(String accountNumber, BigDecimal amount) {
        findAccount(accountNumber).withdraw(amount);

        LOGGER.info(() -> "Withdrawal completed for " + accountNumber);
    }

    /**
     * Transfers money from one bank account to another.
     *
     * <p>The method validates both accounts before modifying their balances.
     * It checks that:
     * <ul>
     *     <li>Source and destination accounts are different.</li>
     *     <li>Both accounts exist.</li>
     *     <li>The transfer amount is greater than zero.</li>
     *     <li>Neither account is frozen.</li>
     *     <li>The source account retains the required minimum balance
     *         after the transfer.</li>
     * </ul>
     *
     * <p>The source account is debited first, followed by a credit to
     * the destination account. If the destination credit fails with
     * a RuntimeException, a compensating credit is attempted on the
     * source account to restore its balance.
     *
     * <p>The synchronized block serializes transfer operations performed
     * through this service instance.
     *
     * @param fromNumber the account number of the source account
     * @param toNumber the account number of the destination account
     * @param amount the amount to transfer; must be greater than zero
     *
     * @throws IllegalArgumentException if the account numbers are null,
     *         identical, or refer to accounts that do not exist, or if
     *         the transfer amount is invalid
     * @throws IllegalStateException if either account is frozen or the
     *         source account cannot maintain the minimum balance
     *
     * @throws RuntimeException if a debit or credit operation fails;
     *         a failed destination credit triggers an attempt to restore
     *         the source account balance
     */
    public void transfer(
            String fromNumber,
            String toNumber,
            BigDecimal amount) {

        if (fromNumber == null || toNumber == null
                || fromNumber.equals(toNumber))
            throw new IllegalArgumentException(
                    "Distinct source and destination accounts are required");

        BankAccount from = findAccount(fromNumber);
        BankAccount to = findAccount(toNumber);

        synchronized (this) {

            // Validate destination before debiting source.
            // Deposit validation includes amount and frozen-state checks.
            if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0)
                throw new IllegalArgumentException(
                        "Amount must be greater than zero");

            if (from.isFrozen() || to.isFrozen())
                throw new IllegalStateException(
                        "Both accounts must be active");

            if (from.getBalance().subtract(amount)
                    .compareTo(BankAccount.MINIMUM_BALANCE) < 0)
                throw new IllegalStateException(
                        "Insufficient funds or minimum balance violation");

            from.withdraw(amount);

            try {
                to.deposit(amount);
            } catch (RuntimeException ex) {

                // Restore the source account if destination credit fails.
                toDepositRollback(from, amount);

                throw ex;
            }
        }

        LOGGER.info(() ->
                "Transfer completed from " + fromNumber + " to " + toNumber);
    }

    /**
     * Restores the specified amount to the source account.
     *
     * <p>This method is used as a compensating operation when a destination
     * account credit fails during a fund transfer.
     *
     * @param source the source account whose balance must be restored
     * @param amount the amount to credit back to the source account
     */
    private void toDepositRollback(
            BankAccount source,
            BigDecimal amount) {

        // A compensating credit restores the source account balance.
        source.deposit(amount);
    }
}
