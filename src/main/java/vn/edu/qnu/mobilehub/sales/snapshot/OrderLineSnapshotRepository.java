package vn.edu.qnu.mobilehub.sales.snapshot;

import java.util.List;
import org.springframework.data.repository.Repository;

/** Read-only repository contract. Use reader to validate coverage of COMPLETED order. */
public interface OrderLineSnapshotRepository extends Repository<OrderLineSnapshot,String> {
    List<OrderLineSnapshot> findByOrderId(String orderId);
}
