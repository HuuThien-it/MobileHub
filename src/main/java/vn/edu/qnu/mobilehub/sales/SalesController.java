package vn.edu.qnu.mobilehub.sales;

import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.edu.qnu.mobilehub.shared.BusinessException;

@Controller
@RequestMapping("/cart")
class SalesController {
    private final CartService carts;
    private final CheckoutService checkout;
    SalesController(CartService carts,CheckoutService checkout){this.carts=carts;this.checkout=checkout;}
    private Cart cart(HttpSession session) {
        Cart cart=(Cart)session.getAttribute("cart");
        if(cart==null){cart=new Cart();session.setAttribute("cart",cart);}
        return cart;
    }
    @GetMapping
    String show(HttpSession session,Model model){
        synchronized(session){
            var cart=cart(session);
            model.addAttribute("items",cart.items());
            try { var quote=carts.quote(cart);session.setAttribute("quote",quote);model.addAttribute("quote",quote); }
            catch(BusinessException e){session.removeAttribute("quote");model.addAttribute("error",e.getMessage());}
        }
        return "cart";
    }
    @PostMapping("/change")
    String change(@RequestParam String id,@RequestParam(defaultValue="") String quantity,@RequestParam(defaultValue="false") boolean add,
                @RequestParam(defaultValue="false") boolean fromProducts,HttpSession session,RedirectAttributes flash){
        synchronized(session){
            try {carts.change(cart(session),id,Integer.parseInt(quantity),add);session.removeAttribute("quote");
              flash.addFlashAttribute("success","Đã cập nhật giỏ hàng.");}
            catch(NumberFormatException e){flash.addFlashAttribute("error","Số lượng phải là số nguyên từ 1 đến 1.000.000.");}
            catch(BusinessException e){flash.addFlashAttribute("error",e.getMessage());}
        }
        return fromProducts?"redirect:/products":"redirect:/cart";
    }
    @PostMapping("/remove")
    String remove(@RequestParam String id,HttpSession session){
        synchronized(session){cart(session).remove(id);session.removeAttribute("quote");}
        return "redirect:/cart";
    }
    @PostMapping("/checkout")
    String checkout(@RequestParam String requestId,@RequestParam(defaultValue="false") boolean simulateFailure,
                    Principal seller,HttpSession session,RedirectAttributes flash){
        synchronized(session){
            try {
                var quote=(CartService.Quote)session.getAttribute("quote");
                // Một lần gửi lại mã cũ không được sử dụng hoặc xóa báo giá mới.
                var submittedQuote = quote!=null && requestId.equals(quote.id()) ? quote : null;
                String id=checkout.confirm(seller.getName(),requestId,submittedQuote,simulateFailure);
                if(quote!=null && requestId.equals(quote.id())){cart(session).clear();session.removeAttribute("quote");}
                flash.addFlashAttribute("success","Bán hàng thành công.");
                return "redirect:/orders/"+id;
            } catch(BusinessException e){flash.addFlashAttribute("error",e.getMessage());}
            catch(org.salespointframework.order.OrderCompletionFailure | org.springframework.dao.DataAccessException e){
                flash.addFlashAttribute("error","Không hoàn tất giao dịch. Vui lòng kiểm tra tồn kho và thử lại.");
            }
        }
        return "redirect:/cart";
    }
}
