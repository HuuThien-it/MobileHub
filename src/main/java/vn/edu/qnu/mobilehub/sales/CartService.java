package vn.edu.qnu.mobilehub.sales;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.shared.BusinessException;

@Service
public class CartService {
    private final ProductService products;
    private final Accounts accounts;
    public CartService(ProductService products, Accounts accounts) {
        this.products=products; this.accounts=accounts;
    }
    public record Line(String id, String sku, String name, int quantity, long unitPrice, long subtotal) {}
    public record Quote(String id, String actorId, String sessionId, String cartId, long revision,
                        List<Line> lines, long total) {
        public Quote { lines = List.copyOf(lines); }
        public boolean matchesCart(Cart.State state) {
            if (state == null || !cartId.equals(state.id()) || revision != state.revision()
                    || lines.size() != state.items().size()) return false;
            return lines.stream().allMatch(l -> Objects.equals(state.items().get(l.id()), l.quantity()));
        }
    }

    @Transactional(readOnly=true)
    public void change(String actor, Cart cart, String id, int quantity, boolean add) {
        accounts.require(actor, Accounts.STAFF);
        synchronized (cart) {
            if (quantity <= 0 || quantity > Cart.MAX_QUANTITY_PER_PRODUCT) throw new BusinessException("Số lượng phải từ 1 đến 1.000.000.");
            var current = cart.items();
            long next = add ? (long) current.getOrDefault(id,0) + quantity : quantity;
            if (next > Cart.MAX_QUANTITY_PER_PRODUCT)
                throw new BusinessException("Tổng số lượng mỗi sản phẩm không được vượt 1.000.000.");
            var p = products.require(id);
            if (!p.isActive() || products.stock(p).getQuantity().getAmount().longValueExact() < next)
                throw new BusinessException("Sản phẩm ngừng bán hoặc không đủ tồn kho.");
            if (!current.containsKey(id) && current.size()>=100) throw new BusinessException("Giỏ quá nhiều dòng.");
            cart.put(id, (int) next);
        }
    }

    @Transactional(readOnly=true)
    public Quote quote(String actor, String sessionId, Cart cart) {
        String actorId = accounts.require(actor, Accounts.STAFF).getId().toString();
        if (sessionId == null || sessionId.isBlank()) throw new BusinessException("Phiên bán hàng không hợp lệ.");
        synchronized (cart) {
            var state = cart.state();
            var lines = new ArrayList<Line>();
            var inactive = new ArrayList<String>();
            long total=0;
            for (var entry: state.items().entrySet()) {
                var p = products.require(entry.getKey());
                if (!p.isActive()) { inactive.add(entry.getKey()); continue; }
                long price=p.getPrice().getNumber().longValueExact();
                int quantity=entry.getValue();
                if (price<=0 || quantity<=0 || quantity>Cart.MAX_QUANTITY_PER_PRODUCT)
                    throw new BusinessException("Giá hoặc số lượng không hợp lệ.");
                long subtotal=Math.multiplyExact(price,quantity);
                total=Math.addExact(total,subtotal);
                lines.add(new Line(entry.getKey(),p.getSku(),p.getName(),quantity,price,subtotal));
            }
            if (!inactive.isEmpty()) {
                inactive.forEach(cart::remove);
                throw new BusinessException("Đã loại sản phẩm ngừng kinh doanh khỏi giỏ. Vui lòng xem lại báo giá.");
            }
            lines.sort(Comparator.comparing(Line::id));
            return new Quote(UUID.randomUUID().toString(), actorId, sessionId, state.id(), state.revision(), lines,total);
        }
    }
}
