package vn.edu.qnu.mobilehub.catalog;

import java.security.Principal;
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
    String create(@RequestParam String sku,@RequestParam String name,@RequestParam long price,
        @RequestParam String brand,@RequestParam int warranty,Principal user,RedirectAttributes flash) {
        try { products.create(user.getName(),sku,name,price,brand,warranty); flash.addFlashAttribute("success","Đã thêm sản phẩm."); }
        catch(BusinessException e){flash.addFlashAttribute("error",e.getMessage());}
        return "redirect:/products";
    }
    @PostMapping("/manage/products/{id}")
    String update(@PathVariable String id,@RequestParam String name,@RequestParam long price,
        @RequestParam String brand,@RequestParam int warranty,@RequestParam boolean active,Principal user,RedirectAttributes flash) {
        try { products.update(user.getName(),id,name,price,brand,warranty,active); flash.addFlashAttribute("success","Đã cập nhật sản phẩm."); }
        catch(BusinessException e){flash.addFlashAttribute("error",e.getMessage());}
        return "redirect:/products";
    }
}
