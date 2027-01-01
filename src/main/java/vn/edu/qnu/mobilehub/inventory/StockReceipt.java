package vn.edu.qnu.mobilehub.inventory;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import java.time.LocalDateTime;

@Entity
@Table(uniqueConstraints=@UniqueConstraint(name="uq_receipt_actor_request",columnNames={"actorId","requestId"}))
@Immutable
public class StockReceipt {
    @Id private String id;
    @Column(updatable=false) private String productId;
    @Column(updatable=false) private String sku;
    @Column(updatable=false) private String actor;
    // Legacy rows used receipt id as requestId and did not store stable actor ID.
    @Column(updatable=false) private String actorId;
    @Column(updatable=false,length=36) private String requestId;
    @Column(updatable=false) private long quantity;
    @Column(updatable=false) private LocalDateTime receivedAt;
    // Legacy receipts lack the actual resulting quantity; do not backfill from current stock.
    @Column(updatable=false) private Long resultingQuantity;
    protected StockReceipt() {}
    public StockReceipt(String requestId, String productId, String sku, String actor, String actorId,
                        long quantity, long resultingQuantity) {
        this.id=java.util.UUID.randomUUID().toString();
        this.requestId=requestId; this.actorId=actorId;
        this.productId=productId; this.sku=sku; this.actor=actor; this.quantity=quantity;
        this.receivedAt=LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS); this.resultingQuantity=resultingQuantity;
    }
    public String getId(){return id;}
    public String getRequestId(){return requestId==null?id:requestId;}
    public String getProductId(){return productId;}
    public String getSku(){return sku;}
    public String getActor(){return actor;}
    public long getQuantity(){return quantity;}
    public LocalDateTime getReceivedAt(){return receivedAt;}
    public Long getResultingQuantity(){return resultingQuantity;}
}
