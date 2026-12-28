package vn.edu.qnu.mobilehub.inventory;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
public class StockReceipt {
    @Id private String id;
    private String productId;
    private String sku;
    private String actor;
    private long quantity;
    private LocalDateTime receivedAt;
    protected StockReceipt() {}
    public StockReceipt(String id, String productId, String sku, String actor, long quantity) {
        this.id=id; this.productId=productId; this.sku=sku; this.actor=actor; this.quantity=quantity;
        this.receivedAt=LocalDateTime.now();
    }
    public String getId(){return id;}
    public String getProductId(){return productId;}
    public String getSku(){return sku;}
    public String getActor(){return actor;}
    public long getQuantity(){return quantity;}
    public LocalDateTime getReceivedAt(){return receivedAt;}
}
