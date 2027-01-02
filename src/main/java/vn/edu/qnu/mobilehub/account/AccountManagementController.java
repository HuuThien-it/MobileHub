package vn.edu.qnu.mobilehub.account;

import java.security.Principal;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.edu.qnu.mobilehub.shared.BusinessException;

@Controller
@RequestMapping("/manage/accounts")
class AccountManagementController {

    private final AccountManagementService service;

    AccountManagementController(AccountManagementService service) {
        this.service = service;
    }

    @GetMapping
    String list(@RequestParam(defaultValue="") String q,
                Principal user, Model model) {

        model.addAttribute("manager", true);
        model.addAttribute("accounts",
            service.search(user.getName(), q));
        model.addAttribute("q", q);
        return "accounts";
    }

    @PostMapping
    String create(
            @RequestParam String username,
            @RequestParam String password,
            @RequestParam(defaultValue="") String firstname,
            @RequestParam(defaultValue="") String lastname,
            @RequestParam(defaultValue="") String email,
            Principal user, RedirectAttributes flash) {

        return execute(flash, "Đã tạo tài khoản nhân viên.",
            () -> service.create(user.getName(), username,
                password, firstname, lastname, email));
    }

    @PostMapping("/update")
    String update(
            @RequestParam String username,
            @RequestParam(defaultValue="") String firstname,
            @RequestParam(defaultValue="") String lastname,
            @RequestParam(defaultValue="") String email,
            Principal user, RedirectAttributes flash) {

        return execute(flash, "Đã cập nhật tài khoản.",
            () -> service.update(user.getName(), username,
                firstname, lastname, email));
    }

    @PostMapping("/password")
    String password(
            @RequestParam String username,
            @RequestParam String password,
            Principal user, RedirectAttributes flash) {

        return execute(flash, "Đã đặt lại mật khẩu.",
            () -> service.resetPassword(
                user.getName(), username, password));
    }

    @PostMapping("/status")
    String status(
            @RequestParam String username,
            @RequestParam boolean enabled,
            Principal user, RedirectAttributes flash) {

        return execute(flash,
            enabled ? "Đã mở khóa tài khoản."
                    : "Đã khóa tài khoản.",
            () -> service.setEnabled(
                user.getName(), username, enabled));
    }

    private String execute(RedirectAttributes flash,
            String message, Runnable action) {

        try {
            action.run();
            flash.addFlashAttribute("success", message);
        } catch (BusinessException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            flash.addFlashAttribute("error",
                "Không thể lưu tài khoản. Vui lòng thử lại.");
        }

        return "redirect:/manage/accounts";
    }
}