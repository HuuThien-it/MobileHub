package vn.edu.qnu.mobilehub.sales;

import jakarta.persistence.EntityManager;
import org.javamoney.moneta.Money;
import org.salespointframework.order.*;
import org.salespointframework.payment.Cash;
import org.salespointframework.quantity.Quantity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.shared.*;

@Service
public class CheckoutService {
    private final Accounts accounts;
    private final ProductService products;
    private final OrderManagement<Order> orders;
    private final StoreLock lock;
    private final EntityManager em;
    private final PaymentSimulation payment;
    public CheckoutService(Accounts accounts, ProductService products, OrderManagement<Order> orders,
                           StoreLock lock, EntityManager em, PaymentSimulation payment) {
        this.accounts=accounts; this.products=products; this.orders=orders; this.lock=lock; this.em=em; this.payment=payment;
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String confirm(String actor, String requestId, CartService.Quote quote, boolean simulateFailure) {
        var seller=accounts.require(actor, Accounts.STAFF);
        lock.acquire();
        if (requestId==null || !requestId.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")) throw new BusinessException("Mã xác nhận không hợp lệ.");
        var existing=em.createQuery("select r from SaleRequest r where r.actor=:actor and r.requestId=:id", SaleRequest.class)
            .setParameter("actor",actor).setParameter("id",requestId).getResultList();
        if (!existing.isEmpty()) {
            var recorded = existing.get(0);
            if (simulateFailure || (quote != null && (!requestId.equals(quote.id()) || !recorded.matches(QuoteFingerprint.of(quote)))))
                throw new BusinessException("Mã xác nhận đã được sử dụng cho nội dung khác.");
            return recorded.getOrderId();
        }
        if (quote==null || !requestId.equals(quote.id()) || quote.lines().isEmpty()) throw new BusinessException("Giỏ rỗng hoặc báo giá hết hiệu lực.");
        var order=new Order(seller.getId(), Cash.CASH);
        long total=0;
        var seen=new java.util.HashSet<String>();
        for (var line:quote.lines()) {
            var p=products.require(line.id());
            if (!seen.add(line.id()) || !p.isActive() || line.quantity()<=0 || line.quantity()>Cart.MAX_QUANTITY_PER_PRODUCT
                    || !products.stock(p).hasSufficientQuantity(Quantity.of(line.quantity())))
                throw new BusinessException("Sản phẩm ngừng bán hoặc tồn kho không đủ.");
            long price=p.getPrice().getNumber().longValueExact();
            if (price<=0 || price!=line.unitPrice()) throw new BusinessException("Giá đã thay đổi, vui lòng xác nhận báo giá mới.");
            long subtotal=Math.multiplyExact(price,line.quantity());
            if (subtotal!=line.subtotal() || !p.getName().equals(line.name()))
                throw new BusinessException("Thông tin sản phẩm đã thay đổi, vui lòng xác nhận báo giá mới.");
            total=Math.addExact(total,subtotal);
            order.addOrderLine(p,Quantity.of(line.quantity()));
        }
        if (total!=quote.total()) throw new BusinessException("Tổng tiền đã thay đổi.");
        if (!payment.accept(simulateFailure)) throw new BusinessException("Thanh toán mô phỏng thất bại.");
        // Salespoint 10.1.0: Totalable rỗng trả ZERO_EURO. Dòng phụ phí 0 VND
        // giữ nguyên tổng và thống nhất đơn vị tiền; không tạo phụ phí thực.
        order.addChargeLine(Money.of(0,"VND"),"Phụ phí: 0 VND");
        if (!order.getTotal().isEqualTo(Money.of(total,"VND"))) throw new BusinessException("Tổng tiền đơn hàng không nhất quán.");
        order=orders.save(order);
        if (!orders.payOrder(order)) throw new BusinessException("Không thể xác nhận thanh toán.");
        // Listener OrderCompleted của Salespoint giảm tồn. Không tự trừ lần thứ hai.
        orders.completeOrder(order);
        String orderId=order.getId().toString();
        em.persist(new SaleRequest(actor,requestId,orderId,QuoteFingerprint.of(quote)));
        em.flush();
        return orderId;
    }
}
