package vn.edu.qnu.mobilehub.sales;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.shared.BusinessException;

@Service
public class CartService {
    private final ProductService products;
    public CartService(ProductService products) { this.products=products; }
    public record Line(String id, String name, int quantity, long unitPrice, long subtotal) {}
    public record Quote(String id, List<Line> lines, long total) {}
    @Transactional(readOnly=true)
    public void change(Cart cart, String id, int quantity, boolean add) {
        if (quantity <= 0 || quantity > Cart.MAX_QUANTITY_PER_PRODUCT) throw new BusinessException("Số lượng phải từ 1 đến 1.000.000.");
        long next = add ? (long) cart.items().getOrDefault(id,0) + quantity : quantity;
        if (next > Cart.MAX_QUANTITY_PER_PRODUCT)
            throw new BusinessException("Tổng số lượng mỗi sản phẩm không được vượt 1.000.000.");
        var p = products.require(id);
        if (!p.isActive() || products.stock(p).getQuantity().getAmount().longValueExact() < next)
            throw new BusinessException("Sản phẩm ngừng bán hoặc không đủ tồn kho.");
        if (!cart.items().containsKey(id) && cart.items().size()>=100) throw new BusinessException("Giỏ quá nhiều dòng.");
        cart.put(id, (int) next);
    }
    @Transactional(readOnly=true)
    public Quote quote(Cart cart) {
        var lines = new ArrayList<Line>();
        long total=0;
        for (var entry: cart.items().entrySet()) {
            var p = products.require(entry.getKey());
            if (!p.isActive()) throw new BusinessException("Có sản phẩm ngừng kinh doanh, hãy xóa khỏi giỏ.");
            long price=p.getPrice().getNumber().longValueExact();
            int quantity=entry.getValue();
            if (price<=0 || quantity<=0 || quantity>Cart.MAX_QUANTITY_PER_PRODUCT) throw new BusinessException("Giá hoặc số lượng không hợp lệ.");
            long subtotal=Math.multiplyExact(price,quantity);
            total=Math.addExact(total,subtotal);
            lines.add(new Line(entry.getKey(),p.getName(),quantity,price,subtotal));
        }
        lines.sort(Comparator.comparing(Line::id));
        return new Quote(UUID.randomUUID().toString(), List.copyOf(lines),total);
    }
}
