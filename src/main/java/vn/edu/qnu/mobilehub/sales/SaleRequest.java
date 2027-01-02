package vn.edu.qnu.mobilehub.sales;

import jakarta.persistence.*;

/** Kết quả SALE đã commit; quoteId là khóa tiêu thụ Quote độc lập với requestId. */
@Entity
@Table(uniqueConstraints={
    @UniqueConstraint(columnNames={"actor","requestId"}),
    @UniqueConstraint(name="uq_sale_request_quote", columnNames="quoteId"),
    @UniqueConstraint(name="uq_sale_actor_id_request", columnNames={"actorId","requestId"})
})
public class SaleRequest {
    @Id private String id;
    private String actor;
    private String requestId;
    private String orderId;
    @Column(length=64) private String quoteFingerprint;
    // Nullable để giữ nguyên lịch sử trước DR05; không suy diễn binding còn thiếu.
    private String actorId;
    @Column(length=36) private String quoteId;
    @Column(length=64) private String sessionFingerprint;
    @Column(length=36) private String cartId;
    private Long cartRevision;
    protected SaleRequest() {}
    public SaleRequest(String actor, String requestId, String orderId, CartService.Quote quote) {
        this.id=java.util.UUID.randomUUID().toString();
        this.actor=actor; this.requestId=requestId; this.orderId=orderId;
        this.quoteFingerprint=QuoteFingerprint.of(quote);
        this.actorId=quote.actorId(); this.quoteId=quote.id(); this.sessionFingerprint=hashSession(quote.sessionId());
        this.cartId=quote.cartId(); this.cartRevision=quote.revision();
    }
    public String getOrderId(){return orderId;}
    boolean hasBinding() {
        return actorId!=null && quoteId!=null && sessionFingerprint!=null && cartId!=null
                && cartRevision!=null && quoteFingerprint!=null;
    }
    private static String hashSession(String session) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(session.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    boolean matches(String sellerId, String session, String submittedQuoteId, CartService.Quote quote) {
        return hasBinding() && actorId.equals(sellerId) && sessionFingerprint.equals(hashSession(session))
                && quoteId.equals(submittedQuoteId)
                && (quote==null || quoteFingerprint.equals(QuoteFingerprint.of(quote)));
    }
}
