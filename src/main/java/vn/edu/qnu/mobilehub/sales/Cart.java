package vn.edu.qnu.mobilehub.sales;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import vn.edu.qnu.mobilehub.shared.BusinessException;

/** Giỏ riêng trong HTTP session; chưa đặt giữ tồn kho. */
public class Cart {
    public static final int MAX_QUANTITY_PER_PRODUCT = 1_000_000;
    private final String id = UUID.randomUUID().toString();
    private long revision;
    private final Map<String,Integer> items = new LinkedHashMap<>();

    public record State(String id, long revision, Map<String,Integer> items) {
        public State { items = Map.copyOf(items); }
    }

    public synchronized State state() { return new State(id, revision, items); }
    public synchronized Map<String,Integer> items() { return Map.copyOf(items); }
    public synchronized void put(String id, int quantity) {
        if (quantity <= 0 || quantity > MAX_QUANTITY_PER_PRODUCT)
            throw new BusinessException("Số lượng phải từ 1 đến 1.000.000.");
        if (!java.util.Objects.equals(items.get(id), quantity)) {
            items.put(id, quantity);
            revision++;
        }
    }
    public synchronized void remove(String id) {
        if (items.remove(id) != null) revision++;
    }
    public synchronized void clear() {
        if (!items.isEmpty()) { items.clear(); revision++; }
    }
    /** Chỉ gọi sau khi transaction sale đã commit. */
    public synchronized boolean clearIfRevision(String expectedId, long expectedRevision) {
        if (!id.equals(expectedId) || revision != expectedRevision) return false;
        clear();
        return true;
    }
}
