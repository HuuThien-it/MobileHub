package vn.edu.qnu.mobilehub.inventory;

import java.security.Principal;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.shared.BusinessException;

@Controller
class InventoryController {
    private final InventoryService inventory;
    private final ProductService products;
    private final Accounts accounts;
    InventoryController(InventoryService inventory,ProductService products,Accounts accounts) {
        this.inventory=inventory;this.products=products;this.accounts=accounts;
    }
    @GetMapping("/inventory")
    String list(Principal user,Model model) {
        boolean manager=accounts.isManager(user.getName());
        model.addAttribute("manager",manager);
        model.addAttribute("products",products.search("",manager));
        model.addAttribute("requestId",UUID.randomUUID().toString());
        if(manager) model.addAttribute("receipts",inventory.receipts(user.getName()));
        return "inventory";
    }
    @PostMapping("/manage/inventory/replenish")
    String replenish(@RequestParam String id,@RequestParam String requestId,@RequestParam(defaultValue="") String quantity,
          Principal user,RedirectAttributes flash) {
        try { long newStock=inventory.replenish(user.getName(),requestId,id,Long.parseLong(quantity));
              flash.addFlashAttribute("success","Nhập hàng thành công. Mã phiếu: "+requestId+". Tồn hiện tại: "+newStock); }
        catch(NumberFormatException e){flash.addFlashAttribute("error","Số lượng nhập phải là số nguyên từ 1 đến 1.000.000.");}
        catch(BusinessException e){flash.addFlashAttribute("error",e.getMessage());}
        catch(org.springframework.dao.DataAccessException e){flash.addFlashAttribute("error","Không hoàn tất nhập hàng. Vui lòng thử lại.");}
        return "redirect:/inventory";
    }
}
