package vn.edu.qnu.mobilehub.sales;

import jakarta.persistence.*;
@Entity
@Table(uniqueConstraints=@UniqueConstraint(columnNames={"actor","requestId"}))
public class SaleRequest {
    @Id private String id;
    private String actor;
    private String requestId;
    private String orderId;
    @Column(length=64) private String quoteFingerprint;
    protected SaleRequest() {}
    public SaleRequest(String actor, String requestId, String orderId, String quoteFingerprint) {
        this.id=java.util.UUID.randomUUID().toString(); this.actor=actor; this.requestId=requestId; this.orderId=orderId; this.quoteFingerprint=quoteFingerprint;
    }
    public String getOrderId(){return orderId;}
    public boolean matches(String fingerprint){return quoteFingerprint!=null && quoteFingerprint.equals(fingerprint);}
}
