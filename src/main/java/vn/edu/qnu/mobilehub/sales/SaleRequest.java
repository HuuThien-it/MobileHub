package vn.edu.qnu.mobilehub.sales;

import jakarta.persistence.*;
@Entity
@Table(uniqueConstraints=@UniqueConstraint(columnNames={"actor","requestId"}))
public class SaleRequest {
    @Id private String id;
    private String actor;
    private String requestId;
    private String orderId;
    protected SaleRequest() {}
    public SaleRequest(String actor, String requestId, String orderId) {
        this.id=java.util.UUID.randomUUID().toString(); this.actor=actor; this.requestId=requestId; this.orderId=orderId;
    }
    public String getOrderId(){return orderId;}
}
