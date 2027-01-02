package vn.edu.qnu.mobilehub.sales.snapshot;

import java.util.*;
import org.salespointframework.order.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.qnu.mobilehub.shared.BusinessException;

/** Hợp đồng cho HistoryService: gọi sau khi đã kiểm tra quyền/ownership. Không đọc catalog. */
@Service
public class OrderLineSnapshotReader {
    private final OrderLineSnapshotRepository repository;
    public OrderLineSnapshotReader(OrderLineSnapshotRepository repository) { this.repository=repository; }

    public record Line(String lineId, String productId, String sku, String name,
                       long unitPrice, long quantity, long subtotal) {}

    @Transactional(readOnly=true)
    public List<Line> readCompleted(Order order) {
        if (!order.isCompleted()) throw new BusinessException("Chỉ đọc snapshot của đơn COMPLETED.");
        String orderId=order.getId().toString();
        var byId=new HashMap<String,OrderLineSnapshot>();
        for (var snapshot:repository.findByOrderId(orderId))
            if (byId.put(snapshot.getLineId(),snapshot)!=null) throw invalid(orderId);
        var result=new ArrayList<Line>();
        for (var l:order.getOrderLines()) {
            String lineId=String.valueOf(l.getId());
            var s=byId.remove(lineId);
            // Kiểm chéo với dữ liệu đơn đã lưu, tuyệt đối không tra sản phẩm hiện tại.
            if (s==null || !s.getProductId().equals(l.getProductIdentifier().toString())
                    || !s.getName().equals(l.getProductName()) || s.getQuantity()!=l.getQuantity().getAmount().longValueExact()
                    || s.getSubtotal()!=l.getPrice().getNumber().longValueExact()
                    || s.getSku().isBlank() || s.getUnitPrice()<=0 || s.getQuantity()<=0
                    || s.getSubtotal()%s.getQuantity()!=0 || s.getUnitPrice()!=s.getSubtotal()/s.getQuantity())
                throw invalid(orderId);
            result.add(new Line(lineId,s.getProductId(),s.getSku(),s.getName(),s.getUnitPrice(),s.getQuantity(),s.getSubtotal()));
        }
        if (!byId.isEmpty() || result.isEmpty()) throw invalid(orderId);
        return List.copyOf(result);
    }

    private BusinessException invalid(String orderId) {
        return new BusinessException("Lỗi dữ liệu: đơn "+orderId+" thiếu hoặc có snapshot dòng đơn không nhất quán; cần đối soát lịch sử.");
    }
}
