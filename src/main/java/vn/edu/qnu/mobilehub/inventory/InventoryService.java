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
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long replenish(String actor, String requestId, String productId, long quantity) {
        accounts.require(actor, Accounts.MANAGER); lock.acquire();
        if (quantity <= 0 || quantity > 1_000_000) throw new BusinessException("Số lượng nhập phải là số nguyên dương hợp lệ.");
        if (requestId == null || !requestId.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")) throw new BusinessException("Mã yêu cầu nhập không hợp lệ.");
        var old = em.find(StockReceipt.class, requestId);
        var p = products.require(productId);
        var item = products.stock(p);
        if (old != null) {
            if (!old.getActor().equals(actor) || !old.getProductId().equals(productId) || old.getQuantity()!=quantity)
                throw new BusinessException("Mã yêu cầu đã được sử dụng.");
            return item.getQuantity().getAmount().longValueExact();
        }
        if (!p.isActive()) throw new BusinessException("Sản phẩm đã ngừng kinh doanh.");
        item.increaseQuantity(Quantity.of(quantity));
        inventory.save(item);
        em.persist(new StockReceipt(requestId, productId, p.getSku(), actor, quantity));
        return item.getQuantity().getAmount().longValueExact();
    }
    @Transactional(readOnly=true)
    public List<StockReceipt> receipts(String actor) {
        accounts.require(actor, Accounts.MANAGER);
        return em.createQuery("select r from StockReceipt r order by r.receivedAt desc", StockReceipt.class).getResultList();
    }
}
