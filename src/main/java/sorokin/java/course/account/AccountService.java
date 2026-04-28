package sorokin.java.course.account;

import org.hibernate.SessionFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sorokin.java.course.user.User;
import java.util.Objects;

import java.util.List;
import java.util.Optional;

@Service
public class AccountService {
    private final SessionFactory sessionFactory;
    private final AccountProperties accountProperties;

    public AccountService(SessionFactory sessionFactory, AccountProperties accountProperties) {
        this.sessionFactory = sessionFactory;
        this.accountProperties = accountProperties;
    }

    @Transactional
    public Account createAccount(User user) {
        if (user == null) throw new IllegalArgumentException("user must not be null");

        Account newAccount = new Account(user, accountProperties.getDefaultAmount());
        sessionFactory.getCurrentSession().persist(newAccount);
        return newAccount;
    }

    @Transactional(readOnly = true)
    public Optional<Account> findAccountById(Integer id) {
        if (id == null || id <= 0) return Optional.empty();
        return Optional.ofNullable(sessionFactory.getCurrentSession().get(Account.class, id));
    }

    @Transactional(readOnly = true)
    public List<Account> getUserAccounts(Integer userId) {
        return sessionFactory.getCurrentSession()
                .createQuery("from Account a where a.user.id = :userId", Account.class)
                .setParameter("userId", userId)
                .list();
    }

    @Transactional
    public void withdraw(Integer fromAccountId, Integer amount) {
        validatePositiveAmount(amount);
        Account account = findAccountById(fromAccountId)
                .orElseThrow(() -> new IllegalArgumentException("No account: " + fromAccountId));

        account.setMoneyAmount(account.getMoneyAmount() - amount);
    }

    @Transactional
    public void deposit(Integer toAccountId, Integer amount) {
        validatePositiveAmount(amount);
        Account account = findAccountById(toAccountId)
                .orElseThrow(() -> new IllegalArgumentException("No account: " + toAccountId));

        account.setMoneyAmount(account.getMoneyAmount() + amount);
    }

    @Transactional
    public Account closeAccount(Integer accountId) {
        Account accountToClose = findAccountById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("No account: " + accountId));

        User user = accountToClose.getUser();
        List<Account> userAccounts = user.getAccountList();

        if (userAccounts.size() <= 1) {
            throw new IllegalStateException("Can't close the only one account");
        }

        Account accountToTransferMoney = userAccounts.stream()
                .filter(it -> !it.getId().equals(accountId))
                .findFirst().orElseThrow();

        accountToTransferMoney.setMoneyAmount(accountToTransferMoney.getMoneyAmount() + accountToClose.getMoneyAmount());

        sessionFactory.getCurrentSession().remove(accountToClose);
        return accountToClose;
    }

    @Transactional
    public void transfer(int fromAccountId, int toAccountId, int amount) {
        validatePositiveAmount(amount);
        if (fromAccountId == toAccountId) throw new IllegalArgumentException("Same account");

        Account accountFrom = findAccountById(fromAccountId).orElseThrow();
        Account accountTo = findAccountById(toAccountId).orElseThrow();

        if (accountFrom.getMoneyAmount() < amount) {
            throw new IllegalArgumentException("Not enough money!");
        } else {
            accountFrom.setMoneyAmount(accountFrom.getMoneyAmount() - amount);
        }
        double commission = Objects.equals(accountTo.getUser().getId(), accountFrom.getUser().getId())
                ? 0
                : accountProperties.getTransferCommission();

        int amountToTransfer = (int) Math.round(amount * (1 - commission));
        accountTo.setMoneyAmount(accountTo.getMoneyAmount() + amountToTransfer);
    }

    private void validatePositiveAmount(Integer amount) {
        if (amount == null || amount <= 0) throw new IllegalArgumentException("amount must be > 0");
    }
}