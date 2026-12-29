package vn.edu.qnu.mobilehub.sales;

import java.util.LinkedHashMap;
import java.util.Map;

/** Giỏ riêng trong HTTP session; chưa đặt giữ tồn kho. */
public class Cart {
    public static final int MAX_QUANTITY_PER_PRODUCT = 1_000_000;
    private final Map<String,Integer> items = new LinkedHashMap<>();
    public Map<String,Integer> items() { return Map.copyOf(items); }
    public void put(String id, int quantity) {
        if (quantity <= 0 || quantity > MAX_QUANTITY_PER_PRODUCT)
            throw new vn.edu.qnu.mobilehub.shared.BusinessException("Số lượng phải từ 1 đến 1.000.000.");
        items.put(id, quantity);
    }
    public void remove(String id) { items.remove(id); }
    public void clear() { items.clear(); }
}
