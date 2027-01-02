package vn.edu.qnu.mobilehub.sales;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;

/** Dấu vân tay của báo giá phía máy chủ; thứ tự dòng không làm thay đổi nội dung. */
final class QuoteFingerprint {
    private QuoteFingerprint() {}

    static String of(CartService.Quote quote) {
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeInt(2); // Version của định dạng fingerprint.
                out.writeUTF(quote.id());
                out.writeUTF(quote.actorId());
                out.writeUTF(quote.sessionId());
                out.writeUTF(quote.cartId());
                out.writeLong(quote.revision());
                out.writeInt(quote.lines().size());
                for (var line : quote.lines().stream().sorted(Comparator.comparing(CartService.Line::id)).toList()) {
                    out.writeUTF(line.id());
                    out.writeUTF(line.sku());
                    out.writeUTF(line.name());
                    out.writeInt(line.quantity());
                    out.writeLong(line.unitPrice());
                    out.writeLong(line.subtotal());
                }
                out.writeLong(quote.total());
            }
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray()));
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("Không tạo được dấu vân tay báo giá.", e);
        }
    }
}
