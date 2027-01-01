package vn.edu.qnu.mobilehub.order;

import jakarta.persistence.*;

/** Immutable sale-time data. Checkout permits one line per product per order. */
@Entity
@Table(name="order_line_snapshot", uniqueConstraints=@UniqueConstraint(columnNames={"order_id","product_id"}))
public class OrderLineSnapshot {
    @Id private String id;
    @Column(name="order_id", nullable=false, updatable=false) private String orderId;
    @Column(name="product_id", nullable=false, updatable=false) private String productId;
    @Column(nullable=false, updatable=false) private String sku;
    @Column(nullable=false, updatable=false) private String name;
    @Column(nullable=false, updatable=false) private long quantity;
    @Column(nullable=false, updatable=false) private long unitPrice;
    @Column(nullable=false, updatable=false) private long subtotal;
    protected OrderLineSnapshot() {}
    public OrderLineSnapshot(String orderId, String productId, String sku, String name,
                             long quantity, long unitPrice, long subtotal) {
        if (sku == null || sku.isBlank() || name == null || name.isBlank() || quantity <= 0
                || unitPrice <= 0 || Math.multiplyExact(quantity, unitPrice) != subtotal)
            throw new IllegalArgumentException("Snapshot không hợp lệ.");
        this.id=java.util.UUID.randomUUID().toString(); this.orderId=orderId; this.productId=productId;
        this.sku=sku; this.name=name; this.quantity=quantity; this.unitPrice=unitPrice; this.subtotal=subtotal;
    }
    public String productId(){return productId;}
    public String sku(){return sku;}
    public String name(){return name;}
    public long quantity(){return quantity;}
    public long unitPrice(){return unitPrice;}
    public long subtotal(){return subtotal;}
}
