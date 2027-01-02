package vn.edu.qnu.mobilehub.sales;

import jakarta.persistence.EntityManager;
import java.util.*;
import org.javamoney.moneta.Money;
import org.salespointframework.order.*;
import org.salespointframework.payment.Cash;
import org.salespointframework.quantity.Quantity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.sales.snapshot.*;
import vn.edu.qnu.mobilehub.shared.*;

@Service
public class CheckoutService {
    private final Accounts accounts;
    private final ProductService products;
    private final OrderManagement<Order> orders;
    private final StoreLock lock;
    private final EntityManager em;
    private final PaymentSimulation payment;
    private final OrderLineSnapshotWriter snapshots;
    private final OrderLineSnapshotReader snapshotReader;
    public CheckoutService(Accounts accounts, ProductService products, OrderManagement<Order> orders,
                           StoreLock lock, EntityManager em, PaymentSimulation payment,
                           OrderLineSnapshotWriter snapshots, OrderLineSnapshotReader snapshotReader) {
        this.accounts=accounts; this.products=products; this.orders=orders; this.lock=lock;
        this.em=em; this.payment=payment; this.snapshots=snapshots; this.snapshotReader=snapshotReader;
    }

    public record Result(String orderId, boolean newSale) {}

    /** Actor/session/current cart are server context; quote must be issued/stored server-side. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result confirm(String actor, String sessionId, String requestId, String quoteId,
                          Cart cart, CartService.Quote quote, boolean simulateFailure) {
        var seller=accounts.require(actor, Accounts.STAFF);
        validateIds(sessionId,requestId,quoteId);
        lock.acquire();
        var existing=findRequest(actor,seller.getId().toString(),requestId);
        if (existing.isPresent())
            return replay(existing.get(),seller.getId().toString(),sessionId,quoteId,quote,simulateFailure);

        if (quote==null || !quoteId.equals(quote.id()) || !seller.getId().toString().equals(quote.actorId())
                || !sessionId.equals(quote.sessionId()) || cart==null || !quote.matchesCart(cart.state())
                || quote.lines().isEmpty() || quote.lines().size()>100)
            throw new BusinessException("Giỏ rỗng, sai phiên hoặc báo giá hết hiệu lực.");

        // F04: cùng Quote không được dùng với mã yêu cầu khác, kể cả hai transaction đồng thời.
        // Các writer chung StoreLock; unique quoteId là bảo vệ bổ sung ở DB.
        if (!em.createQuery("select r from SaleRequest r where r.quoteId=:quoteId or (r.quoteId is null and r.actor=:actor and r.requestId=:quoteId)",SaleRequest.class)
                .setParameter("quoteId",quoteId).setParameter("actor",actor).setMaxResults(1).getResultList().isEmpty())
            throw new BusinessException("Báo giá đã hoàn tất bằng mã xác nhận khác.");

        var order=new Order(seller.getId(), Cash.CASH);
        var saleSnapshots=new ArrayList<OrderLineSnapshot>();
        long total=0;
        var seen=new HashSet<String>();
        for (var line:quote.lines()) {
            var p=products.require(line.id());
            if (!seen.add(line.id()) || !p.isActive() || line.quantity()<=0 || line.quantity()>Cart.MAX_QUANTITY_PER_PRODUCT)
                throw new BusinessException("Sản phẩm ngừng bán hoặc số lượng không hợp lệ.");
            // stock() fails closed if missing; never create a missing inventory item here.
            org.salespointframework.inventory.UniqueInventoryItem stock;
            try { stock=products.stock(p); }
            catch (BusinessException missing) { throw new BusinessException("Lỗi dữ liệu: "+missing.getMessage()); }
            if (stock.getQuantity().getAmount().signum()<0)
                throw new BusinessException("Lỗi dữ liệu: tồn kho âm.");
            if (!stock.hasSufficientQuantity(Quantity.of(line.quantity())))
                throw new BusinessException("Tồn kho không đủ.");
            long price=p.getPrice().getNumber().longValueExact();
            if (price<=0 || price!=line.unitPrice()) throw new BusinessException("Giá đã thay đổi, vui lòng xác nhận báo giá mới.");
            long subtotal=Math.multiplyExact(price,line.quantity());
            if (subtotal!=line.subtotal() || !p.getName().equals(line.name()) || !Objects.equals(p.getSku(),line.sku()))
                throw new BusinessException("Thông tin sản phẩm đã thay đổi, vui lòng xác nhận báo giá mới.");
            total=Math.addExact(total,subtotal);
            var orderLine=order.addOrderLine(p,Quantity.of(line.quantity()));
            saleSnapshots.add(new OrderLineSnapshot(String.valueOf(orderLine.getId()),order.getId().toString(),
                    p.getId().toString(),p.getSku(),p.getName(),price,line.quantity(),subtotal));
        }
        if (total!=quote.total()) throw new BusinessException("Tổng tiền đã thay đổi.");
        if (!payment.accept(simulateFailure)) throw new BusinessException("Thanh toán mô phỏng thất bại.");
        // Salespoint 10.1.0: Totalable rỗng trả ZERO_EURO. Giữ workaround VND hiện hành.
        order.addChargeLine(Money.of(0,"VND"),"Phụ phí: 0 VND");
        if (!order.getTotal().isEqualTo(Money.of(total,"VND"))) throw new BusinessException("Tổng tiền đơn hàng không nhất quán.");
        order=orders.save(order);
        if (!orders.payOrder(order)) throw new BusinessException("Không thể xác nhận thanh toán.");
        // Listener OrderCompleted của Salespoint giảm tồn. Không tự trừ lần thứ hai.
        orders.completeOrder(order);
        String orderId=order.getId().toString();
        snapshots.insertAll(saleSnapshots);
        em.persist(new SaleRequest(actor,requestId,orderId,quote));
        em.flush();
        return new Result(orderId,true);
    }

    /** Chỉ truy vấn kết quả đã commit; không bắt đầu sale/giảm tồn khi chưa biết kết quả commit. */
    @Transactional(readOnly=true, isolation=Isolation.READ_COMMITTED)
    public Optional<Result> recover(String actor, String sessionId, String requestId, String quoteId,
                                    CartService.Quote quote, boolean simulateFailure) {
        var seller=accounts.require(actor,Accounts.STAFF);
        validateIds(sessionId,requestId,quoteId);
        return findRequest(actor,seller.getId().toString(),requestId).map(r -> replay(r,seller.getId().toString(),sessionId,quoteId,quote,simulateFailure));
    }

    private Optional<SaleRequest> findRequest(String actor,String actorId,String requestId) {
        return em.createQuery("""
            select r from SaleRequest r where r.requestId=:id
            and (r.actorId=:actorId or (r.actorId is null and r.actor=:actor))
            """,SaleRequest.class).setParameter("actor",actor).setParameter("actorId",actorId)
                .setParameter("id",requestId).getResultList().stream().findFirst();
    }
    private Result replay(SaleRequest recorded,String sellerId,String session,String quoteId,
                          CartService.Quote quote,boolean simulateFailure) {
        if (!recorded.hasBinding())
            throw new BusinessException("Lỗi dữ liệu: mã bán cũ thiếu binding báo giá; cần đối soát đơn đã lưu.");
        if (simulateFailure || !recorded.matches(sellerId,session,quoteId,quote))
            throw new BusinessException("Mã xác nhận đã được sử dụng cho nội dung hoặc phiên khác.");
        var order=orders.get(Order.OrderIdentifier.of(recorded.getOrderId())).filter(Order::isCompleted)
                .orElseThrow(() -> new BusinessException("Lỗi dữ liệu: mã xác nhận không trỏ đến đơn COMPLETED."));
        if (!order.getUserAccountIdentifier().toString().equals(sellerId))
            throw new BusinessException("Lỗi dữ liệu: mã xác nhận không trỏ đến đơn của người bán.");
        snapshotReader.readCompleted(order);
        return new Result(recorded.getOrderId(),false);
    }
    private void validateIds(String sessionId,String requestId,String quoteId) {
        if (!uuid(requestId)) throw new BusinessException("Mã xác nhận không hợp lệ.");
        if (!uuid(quoteId) || sessionId==null || sessionId.isBlank()) throw new BusinessException("Báo giá hoặc phiên không hợp lệ.");
    }
    private boolean uuid(String value) {
        return value!=null && value.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}");
    }
}
