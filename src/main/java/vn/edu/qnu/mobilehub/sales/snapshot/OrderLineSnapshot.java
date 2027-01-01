package vn.edu.qnu.mobilehub.sales.snapshot;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import java.util.Objects;

/** Bất biến; lineId chính là định danh OrderLine do Salespoint cấp. Không tham chiếu catalog. */
@Entity
@Immutable
@Table(name="order_line_snapshot", indexes=@Index(name="idx_snapshot_order", columnList="order_id"))
public class OrderLineSnapshot {
    @Id @Column(name="line_id", nullable=false, updatable=false)
    private String lineId;
    @Column(name="order_id", nullable=false, updatable=false)
    private String orderId;
    @Column(name="product_id", nullable=false, updatable=false)
    private String productId;
    @Column(nullable=false, length=50, updatable=false)
    private String sku;
    @Column(nullable=false, length=150, updatable=false)
    private String name;
    @Column(name="unit_price", nullable=false, updatable=false)
    private long unitPrice;
    @Column(nullable=false, updatable=false)
    private long quantity;
    @Column(nullable=false, updatable=false)
    private long subtotal;

    protected OrderLineSnapshot() {}
    public OrderLineSnapshot(String lineId, String orderId, String productId, String sku,
                             String name, long unitPrice, long quantity, long subtotal) {
        this.lineId=Objects.requireNonNull(lineId);
        this.orderId=Objects.requireNonNull(orderId);
        this.productId=Objects.requireNonNull(productId);
        if (sku==null || sku.isBlank() || sku.length()>50 || name==null || name.isBlank() || name.length()>150
                || unitPrice<=0 || quantity<=0 || subtotal!=Math.multiplyExact(unitPrice,quantity))
            throw new IllegalArgumentException("Snapshot dòng đơn không hợp lệ.");
        this.sku=sku; this.name=name; this.unitPrice=unitPrice; this.quantity=quantity; this.subtotal=subtotal;
    }
    public String getLineId(){return lineId;}
    public String getOrderId(){return orderId;}
    public String getProductId(){return productId;}
    public String getSku(){return sku;}
    public String getName(){return name;}
    public long getUnitPrice(){return unitPrice;}
    public long getQuantity(){return quantity;}
    public long getSubtotal(){return subtotal;}
}
