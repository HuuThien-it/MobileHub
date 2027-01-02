package vn.edu.qnu.mobilehub.inventory;

import java.util.List;
import jakarta.persistence.EntityManager;
import org.salespointframework.inventory.*;
import org.salespointframework.quantity.Quantity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.shared.*;

@Service
public class InventoryService {
    private final ProductService products;
    private final UniqueInventory<UniqueInventoryItem> inventory;
    private final Accounts accounts;
    private final StoreLock lock;
    private final EntityManager em;
    public InventoryService(ProductService products, UniqueInventory<UniqueInventoryItem> inventory,
                            Accounts accounts, StoreLock lock, EntityManager em) {
        this.products=products; this.inventory=inventory; this.accounts=accounts; this.lock=lock; this.em=em;
    }
    /** Keep the same persisted receipt; distinguish a committed replay from a newly created receipt. */
    public record ReceiptResult(StockReceipt receipt, boolean replayed) {}
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long replenish(String actor, String requestId, String productId, long quantity) {
        return replenishReceiptResult(actor,requestId,productId,quantity).receipt().getResultingQuantity();
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StockReceipt replenishReceipt(String actor, String requestId, String productId, long quantity) {
        return replenishReceiptResult(actor,requestId,productId,quantity).receipt();
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReceiptResult replenishReceiptResult(String actor, String requestId, String productId, long quantity) {
        String actorId=accounts.require(actor, Accounts.MANAGER).getId().toString(); lock.acquire();
        if (quantity <= 0 || quantity > 1_000_000) throw new BusinessException("Số lượng nhập phải là số nguyên dương hợp lệ.");
        if (requestId == null || !requestId.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")) throw new BusinessException("Mã yêu cầu nhập không hợp lệ.");
        var old = em.createQuery("""
            select r from StockReceipt r
            where (r.actorId=:actorId and r.requestId=:key)
               or (r.actorId is null and r.requestId is null and r.actor=:actor and r.id=:key)
            """,StockReceipt.class).setParameter("actorId",actorId).setParameter("actor",actor)
                .setParameter("key",requestId).getResultList().stream().findFirst().orElse(null);
        if (old != null) {
            if (!old.getProductId().equals(productId) || old.getQuantity()!=quantity)
                throw new BusinessException("Mã yêu cầu đã được sử dụng.");
            if (old.getResultingQuantity()==null)
                throw new BusinessException("Lỗi dữ liệu: phiếu nhập cũ thiếu tồn tại lúc ghi phiếu; cần đối soát.");
            return new ReceiptResult(old,true);
        }
        var p = products.require(productId);
        UniqueInventoryItem item;
        try { item=products.stock(p); }
        catch (BusinessException missing) { throw new BusinessException("Lỗi dữ liệu: "+missing.getMessage()); }
        if (item.getQuantity().getAmount().signum()<0) throw new BusinessException("Lỗi dữ liệu: tồn kho âm.");
        if (!p.isActive()) throw new BusinessException("Sản phẩm đã ngừng kinh doanh.");
        item.increaseQuantity(Quantity.of(quantity));
        inventory.save(item);
        var receipt=new StockReceipt(requestId,productId,p.getSku(),actor,actorId,quantity,
                item.getQuantity().getAmount().longValueExact());
        em.persist(receipt);
        em.flush();
        return new ReceiptResult(receipt,false);
    }
    @Transactional(readOnly=true)
    public List<StockReceipt> receipts(String actor) {
        accounts.require(actor, Accounts.MANAGER);
        return em.createQuery("select r from StockReceipt r order by r.receivedAt desc", StockReceipt.class).getResultList();
    }
}
