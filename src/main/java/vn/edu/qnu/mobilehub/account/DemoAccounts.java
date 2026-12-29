package vn.edu.qnu.mobilehub.account;

import org.salespointframework.useraccount.*;
import org.salespointframework.useraccount.Password.UnencryptedPassword;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;

@Configuration
@Profile("demo")
class DemoAccounts {
    @Bean
    ApplicationRunner sampleUsers(UserAccountManagement users,
        @Value("${MOBILEHUB_MANAGER_PASSWORD}") String managerPassword,
        @Value("${MOBILEHUB_STAFF_PASSWORD}") String staffPassword) {
        return args -> {
            if (managerPassword.length() < 8 || staffPassword.length() < 8)
                throw new IllegalArgumentException("Mật khẩu demo tối thiểu 8 ký tự.");
            if (users.findByUsername("quanly").isEmpty())
                users.create("quanly", UnencryptedPassword.of(managerPassword), Accounts.MANAGER);
            if (users.findByUsername("nhanvien").isEmpty())
                users.create("nhanvien", UnencryptedPassword.of(staffPassword), Accounts.STAFF);
        };
    }
}
