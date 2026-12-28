package vn.edu.qnu.mobilehub.sales;

import java.util.LinkedHashMap;
import java.util.Map;

/** Giỏ riêng trong HTTP session; chưa đặt giữ tồn kho. */
public class Cart {
    private final Map<String,Integer> items = new LinkedHashMap<>();
    public Map<String,Integer> items() { return Map.copyOf(items); }
    public void put(String id, int quantity) { items.put(id,quantity); }
    public void remove(String id) { items.remove(id); }
    public void clear() { items.clear(); }
}
