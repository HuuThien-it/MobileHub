package vn.edu.qnu.mobilehub.catalog;

import java.security.Principal;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.shared.BusinessException;

@Controller
class ProductController {
    private final ProductService products;
    private final Accounts accounts;
    ProductController(ProductService products, Accounts accounts) { this.products=products; this.accounts=accounts; }
    @GetMapping("/products")
    String products(@RequestParam(defaultValue="") String q, Principal user, Model model) {
        boolean manager=accounts.isManager(user.getName());
        model.addAttribute("manager",manager);
        model.addAttribute("products",products.search(q,manager));
        model.addAttribute("q",q);
        return "products";
    }
    @PostMapping("/manage/products")
    String create(@RequestParam(defaultValue="") String sku,
                  @RequestParam(defaultValue="") String name,
                  @RequestParam(defaultValue="") String price,
                  @RequestParam(defaultValue="") String brand,
                  @RequestParam(defaultValue="") String warranty,
                  Principal user,
                  RedirectAttributes flash) {
        accounts.require(user.getName(), Accounts.MANAGER);
        try {
            products.create(user.getName(), sku, name, parsePrice(price), brand, parseWarranty(warranty));
            flash.addFlashAttribute("success", "Đã thêm sản phẩm.");
        } catch (BusinessException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            flash.addFlashAttribute("error", "Không thể lưu sản phẩm. Vui lòng thử lại.");
        }
        return "redirect:/products";
    }
    @PostMapping("/manage/products/{id}")
    String update(@PathVariable String id,
                  @RequestParam(required=false) String sku,
                  @RequestParam(defaultValue="") String name,
                  @RequestParam(defaultValue="") String price,
                  @RequestParam(defaultValue="") String brand,
                  @RequestParam(defaultValue="") String warranty,
                  @RequestParam(required=false) String active,
                  Principal user,
                  RedirectAttributes flash) {
        accounts.require(user.getName(), Accounts.MANAGER);
        try {
            products.update(user.getName(), id, sku, name, parsePrice(price), brand, parseWarranty(warranty), parseOptionalActive(active));
            flash.addFlashAttribute("success", "Đã cập nhật sản phẩm.");
        } catch (BusinessException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            flash.addFlashAttribute("error", "Không thể cập nhật sản phẩm. Vui lòng thử lại.");
        }
        return "redirect:/products";
    }
    @PostMapping("/manage/products/{id}/discontinue")
    String discontinue(@PathVariable String id, Principal user, RedirectAttributes flash) {
        accounts.require(user.getName(), Accounts.MANAGER);
        try {
            products.discontinue(user.getName(), id);
            flash.addFlashAttribute("success", "Đã ngừng kinh doanh sản phẩm.");
        } catch (BusinessException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            flash.addFlashAttribute("error", "Không thể ngừng kinh doanh sản phẩm. Vui lòng thử lại.");
        }
        return "redirect:/products";
    }
    @PostMapping("/manage/products/{id}/reactivate")
    String reactivate(@PathVariable String id, Principal user, RedirectAttributes flash) {
        accounts.require(user.getName(), Accounts.MANAGER);
        try {
            products.reactivate(user.getName(), id);
            flash.addFlashAttribute("success", "Đã kích hoạt lại sản phẩm.");
        } catch (BusinessException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            flash.addFlashAttribute("error", "Không thể kích hoạt lại sản phẩm. Vui lòng thử lại.");
        }
        return "redirect:/products";
    }
    private static long parsePrice(String raw) {
        String text = raw == null ? "" : raw.strip().trim();
        if (!text.matches("-?\\d+"))
            throw new BusinessException("Giá bán phải là số nguyên từ 1 đến 1.000.000.000 VND.");
        try { return Long.parseLong(text); }
        catch (NumberFormatException e) { throw new BusinessException("Giá bán phải là số nguyên từ 1 đến 1.000.000.000 VND."); }
    }
    private static int parseWarranty(String raw) {
        String text = raw == null ? "" : raw.strip().trim();
        if (!text.matches("-?\\d+"))
            throw new BusinessException("Thời hạn bảo hành phải là số nguyên từ 0 đến 120 tháng.");
        try { return Integer.parseInt(text); }
        catch (NumberFormatException e) { throw new BusinessException("Thời hạn bảo hành phải là số nguyên từ 0 đến 120 tháng."); }
    }
    private static Boolean parseOptionalActive(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String text = raw.strip().trim();
        if ("true".equalsIgnoreCase(text)) return Boolean.TRUE;
        if ("false".equalsIgnoreCase(text)) return Boolean.FALSE;
        throw new BusinessException("Trạng thái sản phẩm không hợp lệ.");
    }
}
