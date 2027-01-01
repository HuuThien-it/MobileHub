package vn.edu.qnu.mobilehub.order;

import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.shared.BusinessException;

@Controller
class HistoryController {

    private final HistoryService history;
    private final Accounts accounts;

    HistoryController(HistoryService history, Accounts accounts) {
        this.history = history;
        this.accounts = accounts;
    }

    @GetMapping("/orders")
    String history(Principal user, Model model) {
        model.addAttribute("manager", accounts.isManager(user.getName()));
        model.addAttribute("orders", history.list(user.getName()));
        return "orders";
    }

    @GetMapping("/orders/{id}")
    String detail(@PathVariable String id,
                  Principal user,
                  Model model,
                  RedirectAttributes redirectAttributes) {

        model.addAttribute("manager", accounts.isManager(user.getName()));

        try {
            model.addAttribute("order", history.detail(user.getName(), id));
            return "order";
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/orders";
        }
    }
}