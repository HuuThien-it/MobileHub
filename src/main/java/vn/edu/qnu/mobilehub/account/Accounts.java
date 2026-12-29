package vn.edu.qnu.mobilehub.account;

import org.salespointframework.useraccount.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class Accounts {
    public static final Role MANAGER = Role.of("MANAGER");
    public static final Role STAFF = Role.of("STAFF");
    private final UserAccountManagement users;
    public Accounts(UserAccountManagement users) { this.users = users; }
    public UserAccount get(String username) {
        return users.findByUsername(username).filter(UserAccount::isEnabled)
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không hợp lệ"));
    }
    public UserAccount require(String username, Role role) {
        var user = get(username);
        if (!user.hasRole(role)) throw new AccessDeniedException("Không có quyền thực hiện");
        return user;
    }
    public boolean isManager(String username) { return get(username).hasRole(MANAGER); }
}
