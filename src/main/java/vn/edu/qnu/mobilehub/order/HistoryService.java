package vn.edu.qnu.mobilehub.order;

import java.util.List;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.salespointframework.order.*;
import org.salespointframework.order.Order.OrderIdentifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.shared.BusinessException;
import vn.edu.qnu.mobilehub.sales.snapshot.OrderLineSnapshotReader;

@Service
public class HistoryService {

    private final OrderManagement<Order> orders;
    private final Accounts accounts;
    private final OrderLineSnapshotReader snapshots;

    public HistoryService(OrderManagement<Order> orders, Accounts accounts, OrderLineSnapshotReader snapshots) {
        this.orders = orders;
        this.accounts = accounts;
        this.snapshots = snapshots;
    }

    public record Line(
        String productId,
        String sku,
        String name,
        long quantity,
        long unitPrice,
        long subtotal
    ) {}

    public record Row(
        String id,
        String seller,
        String date,
        long total,
        List<Line> lines
    ) {
        // Định dạng ngày giờ để hiển thị trên giao diện
        public String formattedDate() {
            return LocalDateTime.parse(date)
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        }
    }

    @Transactional(readOnly = true)
    public List<Row> list(String actor) {

        var user = accounts.get(actor);

        if (!user.hasRole(Accounts.MANAGER)
                && !user.hasRole(Accounts.STAFF)) {
            throw new AccessDeniedException("Không có quyền.");
        }

        var source = user.hasRole(Accounts.MANAGER)
                ? orders.findBy(OrderStatus.COMPLETED)
                : orders.findBy(user);

        return source.stream()
                .filter(Order::isCompleted)
                .map(order -> row(order, false))
                .sorted(java.util.Comparator.comparing(Row::date).reversed())
                .toList();
    }

    @Transactional(readOnly = true)
    public Row detail(String actor, String id) {

        var user = accounts.get(actor);

        var order = orders.get(OrderIdentifier.of(id))
                .filter(Order::isCompleted)
                .orElseThrow(() ->
                    new BusinessException("Không tìm thấy đơn hàng.")
                );

        // Quản lý xem mọi đơn, nhân viên chỉ xem đơn của mình
        if (!user.hasRole(Accounts.MANAGER)
                && (!user.hasRole(Accounts.STAFF)
                || !user.getId().equals(order.getUserAccountIdentifier()))) {

            throw new AccessDeniedException("Không có quyền xem đơn hàng.");
        }

        return row(order, true);
    }

    private Row row(Order order, boolean detail) {
        List<Line> lines = detail ? snapshots.readCompleted(order).stream()
                .map(line -> new Line(line.productId(), line.sku(), line.name(),
                        line.quantity(), line.unitPrice(), line.subtotal()))
                .toList() : List.of();

        return new Row(
            order.getId().toString(),
            order.getUserAccountIdentifier().toString(),
            order.getDateCreated().toString(),
            order.getTotal().getNumber().longValueExact(),
            lines
        );
    }
}