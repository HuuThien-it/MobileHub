package vn.edu.qnu.mobilehub.inventory;

import jakarta.servlet.http.HttpSession;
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
    record PendingReceipt(String actor,String requestId,String productId,String quantity) {}
    InventoryController(InventoryService inventory,ProductService products,Accounts accounts) {
        this.inventory=inventory;this.products=products;this.accounts=accounts;
    }
    @GetMapping("/inventory")
    String list(@RequestParam(defaultValue="all") String alert, Principal user,HttpSession session,Model model) {
        boolean manager=accounts.isManager(user.getName());
        model.addAttribute("manager",manager);
        var rows=products.search("",manager);
        model.addAttribute("products",rows);
        model.addAttribute("stockRows",rows);
        model.addAttribute("requestId",UUID.randomUUID().toString());
        if(manager) {
            var alerts=StockAlerts.evaluate(rows,alert);
            model.addAttribute("alerts",alerts);
            model.addAttribute("stockRows",alerts.rows());
            model.addAttribute("receipts",inventory.receipts(user.getName()));
            var pending=(PendingReceipt)session.getAttribute("pendingReceipt");
            if (pending!=null && pending.actor().equals(user.getName())) model.addAttribute("pendingReceipt",pending);
        }
        return "inventory";
    }
    @PostMapping("/manage/inventory/replenish")
    String replenish(@RequestParam String id,@RequestParam String requestId,@RequestParam(defaultValue="") String quantity,
          Principal user,HttpSession session,RedirectAttributes flash) {
        synchronized(session) {
            var pending=(PendingReceipt)session.getAttribute("pendingReceipt");
            if (pending!=null && pending.actor().equals(user.getName())
                    && (!pending.requestId().equals(requestId) || !pending.productId().equals(id) || !pending.quantity().equals(quantity))) {
                flash.addFlashAttribute("error","Cần xác minh phiếu nhập trước bằng cùng mã và nội dung.");
                return "redirect:/inventory";
            }
            session.setAttribute("pendingReceipt",new PendingReceipt(user.getName(),requestId,id,quantity));
            try {
                var result=inventory.replenishReceiptResult(user.getName(),requestId,id,Long.parseLong(quantity));
                var receipt=result.receipt();
                session.removeAttribute("pendingReceipt");
                String message=result.replayed()?"Đã xác minh phiếu nhập cũ; không nhập thêm.":"Nhập hàng thành công.";
                flash.addFlashAttribute("success",message+" Mã phiếu: "+receipt.getId()+". Mã yêu cầu: "+receipt.getRequestId()+". Tồn sau phiếu: "+receipt.getResultingQuantity());
            } catch(NumberFormatException e){
                session.removeAttribute("pendingReceipt");
                flash.addFlashAttribute("error","Số lượng nhập phải là số nguyên từ 1 đến 1.000.000.");
            } catch(BusinessException e){
                session.removeAttribute("pendingReceipt");
                flash.addFlashAttribute("error",e.getMessage());
            } catch(org.springframework.dao.DataAccessException | org.springframework.transaction.TransactionException | jakarta.persistence.PersistenceException e){
                session.setAttribute("pendingReceipt",new PendingReceipt(user.getName(),requestId,id,quantity));
                flash.addFlashAttribute("error","Chưa xác định được kết quả nhập hàng. Gửi lại cùng mã và nội dung để xác minh.");
            }
            return "redirect:/inventory";
        }
    }
}
