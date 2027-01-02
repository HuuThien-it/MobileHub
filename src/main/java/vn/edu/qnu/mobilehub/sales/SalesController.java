package vn.edu.qnu.mobilehub.sales;

import jakarta.persistence.PersistenceException;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.TransactionException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.edu.qnu.mobilehub.shared.BusinessException;

@Controller
@RequestMapping("/cart")
class SalesController {
    private static final Logger log=LoggerFactory.getLogger(SalesController.class);
    private final CartService carts;
    private final CheckoutService checkout;
    SalesController(CartService carts,CheckoutService checkout){this.carts=carts;this.checkout=checkout;}
    record Pending(String requestId,String quoteId,CartService.Quote quote,boolean simulateFailure) {}
    private Cart cart(HttpSession session) {
        Cart cart=(Cart)session.getAttribute("cart");
        if(cart==null){cart=new Cart();session.setAttribute("cart",cart);}
        return cart;
    }
    @GetMapping
    String show(Principal seller,HttpSession session,Model model){
        synchronized(session){
            var cart=cart(session);
            var pending=(Pending)session.getAttribute("pendingCheckout");
            model.addAttribute("pendingCheckout",pending);
            try {
                // Unresolved transaction: keep command and offer explicit same-key retry.
                var completed=(CartService.Quote)session.getAttribute("completedQuote");
                boolean completedCart=completed!=null && completed.matchesCart(cart.state());
                model.addAttribute("completedCart",completedCart);
                boolean pendingCart=pending!=null && pending.quote()!=null && pending.quote().matchesCart(cart.state());
                if (completedCart || pendingCart) carts.checkActive(seller.getName(),cart);
                var quote=completedCart ? completed
                        : pendingCart ? pending.quote()
                        : carts.quote(seller.getName(),session.getId(),cart);
                if (completed!=null && !completed.matchesCart(cart.state())) session.removeAttribute("completedQuote");
                session.setAttribute("quote",quote);
                model.addAttribute("quote",quote);
            } catch(BusinessException e){
                session.removeAttribute("quote");
                discardStaleSessionQuotes(session,cart);
                model.addAttribute("completedCart",false);
                model.addAttribute("error",e.getMessage());
            }
            model.addAttribute("items",cart.items());
        }
        return "cart";
    }
    @PostMapping("/change")
    String change(@RequestParam String id,@RequestParam(defaultValue="") String quantity,@RequestParam(defaultValue="false") boolean add,
                @RequestParam(defaultValue="false") boolean fromProducts,Principal seller,HttpSession session,RedirectAttributes flash){
        synchronized(session){
            var cart=cart(session);
            try {carts.change(seller.getName(),cart,id,quantity,add);session.removeAttribute("quote");
              flash.addFlashAttribute("success","Đã cập nhật giỏ hàng.");}
            catch(BusinessException e){flash.addFlashAttribute("error",e.getMessage());}
            finally {discardStaleSessionQuotes(session,cart);}
        }
        return fromProducts?"redirect:/products":"redirect:/cart";
    }
    @PostMapping("/remove")
    String remove(@RequestParam String id,Principal seller,HttpSession session,RedirectAttributes flash){
        synchronized(session){
            var cart=cart(session);
            try {carts.remove(seller.getName(),cart,id);session.removeAttribute("quote");}
            catch(BusinessException e){flash.addFlashAttribute("error",e.getMessage());}
            finally {discardStaleSessionQuotes(session,cart);}
        }
        return "redirect:/cart";
    }
    private void discardStaleSessionQuotes(HttpSession session,Cart cart) {
        var state=cart.state();
        for (String key : java.util.List.of("quote","completedQuote")) {
            var quote=(CartService.Quote)session.getAttribute(key);
            if (quote!=null && !quote.matchesCart(state)) session.removeAttribute(key);
        }
        // pendingCheckout is the exact recovery command, NOT a current quote.
    }

    @PostMapping("/checkout")
    String checkout(@RequestParam String requestId,@RequestParam(required=false) String quoteId,
                    @RequestParam(defaultValue="false") boolean simulateFailure,
                    Principal seller,HttpSession session,RedirectAttributes flash){
        synchronized(session){
            // Backwards compatible form submits requestId == quoteId if quoteId is absent.
            String submittedId=quoteId==null?requestId:quoteId;
            var current=(CartService.Quote)session.getAttribute("quote");
            var pending=(Pending)session.getAttribute("pendingCheckout");
            var submittedQuote=current!=null && current.id().equals(submittedId)?current:null;
            if (pending!=null) {
                if (!pending.requestId().equals(requestId) || !pending.quoteId().equals(submittedId)
                        || pending.simulateFailure()!=simulateFailure) {
                    flash.addFlashAttribute("error","Cần xác minh yêu cầu bán trước bằng cùng mã trước khi bán tiếp.");
                    return "redirect:/cart";
                }
                submittedQuote=pending.quote();
            }
            Cart currentCart=cart(session);
            CheckoutService.Result result;
            // Keep exact original command before entering the transaction, not after an error.
            // A lost response after commit can then be recovered without re-quoting the same cart.
            session.setAttribute("pendingCheckout",new Pending(requestId,submittedId,submittedQuote,simulateFailure));
            try {
                // The transaction proxy returns only after commit (for this non-transactional controller).
                result=checkout.confirm(seller.getName(),session.getId(),requestId,submittedId,currentCart,submittedQuote,simulateFailure);
            } catch(BusinessException | org.salespointframework.order.OrderCompletionFailure e){
                session.removeAttribute("pendingCheckout");
                flash.addFlashAttribute("error",e instanceof BusinessException?e.getMessage():"Không hoàn tất đơn do tồn kho hoặc lỗi nghiệp vụ.");
                return "redirect:/cart";
            } catch(DataAccessException | PersistenceException | TransactionException e){
                // A failed reply is not evidence of rollback. Look up the committed request in a separate TX.
                log.warn("Checkout response uncertain for request {}",requestId,e);
                try {
                    var recovered=checkout.recover(seller.getName(),session.getId(),requestId,submittedId,submittedQuote,simulateFailure);
                    if (recovered.isPresent()) return afterCommit(recovered.get(),submittedQuote,currentCart,session,flash);
                } catch(BusinessException conflict) {
                    session.removeAttribute("pendingCheckout");
                    flash.addFlashAttribute("error",conflict.getMessage());
                    return "redirect:/cart";
                } catch(DataAccessException | PersistenceException | TransactionException retryFailure) {
                    log.warn("Could not recover checkout request {}",requestId,retryFailure);
                }
                session.setAttribute("pendingCheckout",new Pending(requestId,submittedId,submittedQuote,simulateFailure));
                flash.addFlashAttribute("error","Chưa xác định được kết quả giao dịch. Giữ nguyên mã xác nhận và thử xác minh lại.");
                return "redirect:/cart";
            }
            return afterCommit(result,submittedQuote,currentCart,session,flash);
        }
    }

    private String afterCommit(CheckoutService.Result result,CartService.Quote submitted,Cart cart,
                               HttpSession session,RedirectAttributes flash) {
        // Never let session cleanup failure convert committed sale into a failure response.
        try {
            if (submitted!=null && submitted.matchesCart(cart.state())) session.setAttribute("completedQuote",submitted);
            if (result.newSale() && submitted!=null && session.getAttribute("cart")==cart
                    && cart.clearIfRevision(submitted.cartId(),submitted.revision())) {
                session.removeAttribute("completedQuote");
                var current=(CartService.Quote)session.getAttribute("quote");
                if (current!=null && current.id().equals(submitted.id())) session.removeAttribute("quote");
            }
            session.removeAttribute("pendingCheckout");
        } catch(RuntimeException e) {
            log.warn("Order {} committed; cart cleanup failed",result.orderId(),e);
            flash.addFlashAttribute("success","Bán hàng thành công. Đơn đã lưu, nhưng không thể dọn giỏ tự động. Vui lòng kiểm tra giỏ.");
            return "redirect:/orders/"+result.orderId();
        }
        flash.addFlashAttribute("success","Bán hàng thành công.");
        return "redirect:/orders/"+result.orderId();
    }
}
