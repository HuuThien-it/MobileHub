package vn.edu.qnu.mobilehub.account;

import java.util.List;
import java.util.Locale;
import java.util.Comparator;
import org.salespointframework.useraccount.*;
import org.salespointframework.useraccount.Password.UnencryptedPassword;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.qnu.mobilehub.shared.BusinessException;
import vn.edu.qnu.mobilehub.shared.StoreLock;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Transactional
public class AccountManagementService {

    private final UserAccountManagement users;
    private final Accounts accounts;
    private final StoreLock storeLock;
    private final SessionRegistry sessions;

    public AccountManagementService(
            UserAccountManagement users, Accounts accounts,
            StoreLock storeLock, SessionRegistry sessions) {
        this.users = users;
        this.accounts = accounts;
        this.storeLock = storeLock;
        this.sessions = sessions;
    }

    public record AccountRow(
            String username, String firstname,
            String lastname, String email,
            String role, boolean enabled,
            boolean editable) {}

    @Transactional(readOnly = true)
    public List<AccountRow> search(String actor, String q) {
        accounts.require(actor, Accounts.MANAGER);
        String keyword = clean(q).toLowerCase(Locale.ROOT);

        return users.findAll().stream()
            .map(u -> new AccountRow(
                u.getUsername(),
                clean(u.getFirstname()),
                clean(u.getLastname()),
                clean(u.getEmail()),
                u.hasRole(Accounts.MANAGER) ? "MANAGER" :
                    u.hasRole(Accounts.STAFF) ? "STAFF" : "OTHER",
                u.isEnabled(),
                u.hasRole(Accounts.STAFF)
                    && !u.hasRole(Accounts.MANAGER)))
            .filter(u -> (u.username() + " " + u.firstname()
                + " " + u.lastname() + " " + u.email())
                .toLowerCase(Locale.ROOT).contains(keyword))
            .sorted(Comparator.comparing(AccountRow::username))
            .toList();
    }

    public void create(String actor, String username,
            String password, String firstname,
            String lastname, String email) {

        storeLock.acquire();
        accounts.require(actor, Accounts.MANAGER);

        username = clean(username).toLowerCase(Locale.ROOT);

        if (!username.matches("[a-z0-9._-]{3,50}"))
            throw new BusinessException(
                "Tên đăng nhập phải từ 3 đến 50 ký tự hợp lệ.");

        validatePassword(password);
        validateProfile(firstname, lastname, email);

        final String normalized = username;
        if (users.findAll().stream().anyMatch(u ->
                u.getUsername().equalsIgnoreCase(normalized)))
            throw new BusinessException("Tên đăng nhập đã tồn tại.");

        var user = users.create(username,
            UnencryptedPassword.of(password), Accounts.STAFF);

        applyProfile(user, firstname, lastname, email);
        users.save(user);
    }

    public void update(String actor, String username,
            String firstname, String lastname, String email) {

        storeLock.acquire();
        var user = requireStaff(actor, username);
        validateProfile(firstname, lastname, email);
        applyProfile(user, firstname, lastname, email);
        users.save(user);
    }

    public void resetPassword(String actor,
            String username, String password) {

        storeLock.acquire();
        var user = requireStaff(actor, username);
        validatePassword(password);
        users.changePassword(user,
            UnencryptedPassword.of(password));

        revokeAfterCommit(user.getUsername());
    }

    public void setEnabled(String actor,
            String username, boolean enabled) {

        storeLock.acquire();
        var user = requireStaff(actor, username);

        user.setEnabled(enabled);
        users.save(user);

        if (!enabled) {
            revokeAfterCommit(user.getUsername());
        }
    }

    private void revokeAfterCommit(String username) {
        TransactionSynchronizationManager.registerSynchronization(
            new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    for (Object principal : sessions.getAllPrincipals()) {
                        String name = principal instanceof UserDetails details
                            ? details.getUsername()
                            : principal instanceof java.security.Principal p
                                ? p.getName()
                                : principal.toString();

                        if (username.equals(name)) {
                            sessions.getAllSessions(principal, false)
                                .forEach(session -> session.expireNow());
                        }
                    }
                }
            }
        );
    }
    private UserAccount requireStaff(
            String actor, String username) {

        var manager = accounts.require(actor, Accounts.MANAGER);

        var target = users.findByUsername(username)
            .orElseThrow(() ->
                new BusinessException("Không tìm thấy tài khoản."));

        if (manager.getId().equals(target.getId())
                || target.hasRole(Accounts.MANAGER)
                || !target.hasRole(Accounts.STAFF))
            throw new BusinessException(
                "Chỉ được quản lý tài khoản nhân viên.");

        return target;
    }

    private static void applyProfile(UserAccount user,
            String firstname, String lastname, String email) {

        user.setFirstname(clean(firstname));
        user.setLastname(clean(lastname));
        user.setEmail(clean(email));
    }

    private static void validateProfile(String firstname,
            String lastname, String email) {

        if (clean(firstname).length() > 100
                || clean(lastname).length() > 100)
            throw new BusinessException("Họ tên quá dài.");

        String value = clean(email);

        if (value.length() > 150 ||
                (!value.isEmpty() &&
                 !value.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")))
            throw new BusinessException("Email không hợp lệ.");
    }

    private static void validatePassword(String password) {
        if (password == null || password.isBlank()
                || password.length() < 8
                || password.getBytes(
                    java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new BusinessException(
                "Mật khẩu tối thiểu 8 ký tự và tối đa 72 byte UTF-8.");
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }
}