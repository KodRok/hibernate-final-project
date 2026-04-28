package sorokin.java.course.user;

import org.hibernate.SessionFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sorokin.java.course.account.AccountService;
import java.util.List;

@Service
public class UserService {
    private final SessionFactory sessionFactory;
    private final AccountService accountService;

    public UserService(SessionFactory sessionFactory, AccountService accountService) {
        this.sessionFactory = sessionFactory;
        this.accountService = accountService;
    }

    @Transactional
    public User createUser(String login) {
        String normalizedLogin = validateLogin(login);

        boolean exists = sessionFactory.getCurrentSession()
                .createQuery("select count(u) > 0 from User u where u.login = :login", Boolean.class)
                .setParameter("login", normalizedLogin)
                .getSingleResult();

        if (exists) {
            throw new IllegalArgumentException("User already exists with login=%s".formatted(normalizedLogin));
        }

        User user = new User(normalizedLogin);
        sessionFactory.getCurrentSession().persist(user);

        var defaultAccount = accountService.createAccount(user);
        user.getAccountList().add(defaultAccount);

        return user;
    }

    @Transactional(readOnly = true)
    public User findUserById(Integer id) {
        validatePositiveId(id);
        User user = sessionFactory.getCurrentSession().get(User.class, id);
        if (user == null) {
            throw new IllegalArgumentException("No such user with id=%s".formatted(id));
        }
        return user;
    }

    @Transactional(readOnly = true)
    public List<User> findAll() {
        return sessionFactory.getCurrentSession()
                .createQuery("from User", User.class)
                .list();
    }

    private String validateLogin(String login) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("login must not be blank");
        }
        return login.trim();
    }

    private void validatePositiveId(Integer id) {
        if (id == null || id <= 0) throw new IllegalArgumentException("user id must be > 0");
    }
}