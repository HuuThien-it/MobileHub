package vn.edu.qnu.mobilehub.catalog;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.javamoney.moneta.Money;
import org.salespointframework.catalog.*;
import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.*;
import org.salespointframework.quantity.Quantity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.shared.*;

@Service
public class ProductService {
    private final Catalog<Product> catalog;
    private final UniqueInventory<UniqueInventoryItem> inventory;
    private final StoreLock lock;
    private final Accounts accounts;
    public ProductService(Catalog<Product> catalog, UniqueInventory<UniqueInventoryItem> inventory,
                          StoreLock lock, Accounts accounts) {
        this.catalog = catalog; this.inventory = inventory; this.lock = lock; this.accounts = accounts;
    }
    public enum StatusFilter {
        ALL, ACTIVE, INACTIVE;
        public static StatusFilter from(String raw) {
            if (raw == null || raw.isBlank()) return ALL;
            return switch (raw.strip().trim().toUpperCase(Locale.ROOT)) {
                case "ACTIVE" -> ACTIVE;
                case "INACTIVE" -> INACTIVE;
                default -> ALL;
            };
        }
        public boolean matches(boolean productActive) {
            return switch (this) {
                case ALL -> true;
                case ACTIVE -> productActive;
                case INACTIVE -> !productActive;
            };
        }
    }
    public record Row(String id, String sku, String name, String brand, int warranty, long price, boolean active, Long stock) {
        public boolean missingStock() { return stock == null; }
    }
    @Transactional(readOnly=true)
    public List<Row> search(String keyword, boolean includeInactive) {
        return search(keyword, null, includeInactive, StatusFilter.ALL);
    }
    @Transactional(readOnly=true)
    public List<Row> search(String keyword, boolean includeInactive, StatusFilter statusFilter) {
        return search(keyword, null, includeInactive, statusFilter);
    }
    @Transactional(readOnly=true)
    public List<Row> search(String keyword, String brand, boolean includeInactive, StatusFilter statusFilter) {
        String query = keyword == null ? "" : keyword.strip().trim().toLowerCase(Locale.ROOT);
        String brandQuery = brand == null ? "" : brand.strip().trim().toLowerCase(Locale.ROOT);
        StatusFilter filter = statusFilter == null ? StatusFilter.ALL : statusFilter;
        return catalog.findAll().stream().filter(MobileProduct.class::isInstance).map(MobileProduct.class::cast)
            .filter(p -> includeInactive || p.isActive())
            .filter(p -> filter.matches(p.isActive()))
            .filter(p -> brandQuery.isEmpty()
                    || (p.getBrand() != null && p.getBrand().strip().trim().toLowerCase(Locale.ROOT).contains(brandQuery)))
            .filter(p -> query.isEmpty()
                    || (p.getSku() != null && p.getSku().toLowerCase(Locale.ROOT).contains(query))
                    || (p.getName() != null && p.getName().toLowerCase(Locale.ROOT).contains(query)))
            .map(this::row).sorted(java.util.Comparator.comparing(Row::sku)).toList();
    }
    @Transactional(readOnly=true)
    public List<String> availableBrands(boolean includeInactive) {
        var distinct = new java.util.TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        catalog.findAll().stream()
                .filter(MobileProduct.class::isInstance)
                .map(MobileProduct.class::cast)
                .filter(p -> includeInactive || p.isActive())
                .map(MobileProduct::getBrand)
                .filter(b -> b != null && !b.isBlank())
                .map(ProductService::cleanText)
                .forEach(b -> distinct.putIfAbsent(b, b));
        return List.copyOf(distinct.values());
    }
    public MobileProduct require(String id) {
        if (id == null || id.isBlank()) throw new BusinessException("Không tìm thấy sản phẩm.");
        return catalog.findById(ProductIdentifier.of(id.strip())).filter(MobileProduct.class::isInstance)
            .map(MobileProduct.class::cast).orElseThrow(() -> new BusinessException("Không tìm thấy sản phẩm."));
    }
    @Transactional(readOnly=true)
    public Optional<UniqueInventoryItem> findStock(MobileProduct p) {
        return inventory.findByProductIdentifier(p.getId());
    }
    public UniqueInventoryItem stock(MobileProduct p) {
        return findStock(p).orElseThrow(() -> new BusinessException("Sản phẩm chưa có bản ghi tồn kho."));
    }
    private Row row(MobileProduct p) {
        Long currentStock = findStock(p)
                .map(item -> item.getQuantity().getAmount().longValueExact())
                .orElse(null);
        return new Row(p.getId().toString(), p.getSku(), p.getName(), p.getBrand(), p.getWarrantyMonths(),
                p.getPrice().getNumber().longValueExact(), p.isActive(), currentStock);
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String create(String actor, String sku, String name, long price, String brand, int warranty) {
        accounts.require(actor, Accounts.MANAGER); lock.acquire();
        String cleanName = cleanText(name);
        String cleanBrand = cleanText(brand);
        validate(cleanName, price, cleanBrand, warranty);
        String normalizedSku = normalizeSku(sku);
        if (normalizedSku.isEmpty() || normalizedSku.length() > 50) throw new BusinessException("Mã SKU không hợp lệ.");
        if (catalog.findAll().stream().filter(MobileProduct.class::isInstance).map(MobileProduct.class::cast)
                .anyMatch(p -> p.getSku() != null && p.getSku().trim().equalsIgnoreCase(normalizedSku)))
            throw new BusinessException("SKU đã tồn tại.");
        var p = catalog.save(new MobileProduct(normalizedSku, cleanName, Money.of(price, "VND"), cleanBrand, warranty));
        inventory.save(new UniqueInventoryItem(p, Quantity.of(0)));
        return p.getId().toString();
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void update(String actor, String id, String name, long price, String brand, int warranty) {
        update(actor, id, null, name, price, brand, warranty);
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void update(String actor, String id, String name, long price, String brand, int warranty, boolean ignoredActive) {
        update(actor, id, null, name, price, brand, warranty);
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void update(String actor, String id, String submittedSku, String name, long price, String brand, int warranty) {
        accounts.require(actor, Accounts.MANAGER); lock.acquire();
        var p = require(id);
        if (submittedSku != null && !normalizeSku(submittedSku).equalsIgnoreCase(p.getSku()))
            throw new BusinessException("Không được phép thay đổi mã SKU.");
        String cleanName = cleanText(name);
        String cleanBrand = cleanText(brand);
        validate(cleanName, price, cleanBrand, warranty);
        p.updateInfo(cleanName, Money.of(price, "VND"), cleanBrand, warranty);
        catalog.save(p);
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void discontinue(String actor, String id) {
        accounts.require(actor, Accounts.MANAGER); lock.acquire();
        var p = require(id);
        p.discontinue();
        catalog.save(p);
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void reactivate(String actor, String id) {
        accounts.require(actor, Accounts.MANAGER); lock.acquire();
        var p = require(id);
        p.reactivate();
        catalog.save(p);
    }
    private static String normalizeSku(String sku) {
        return sku == null ? "" : sku.strip().trim().toUpperCase(Locale.ROOT);
    }
    private static String cleanText(String text) {
        return text == null ? "" : text.strip().trim();
    }
    private void validate(String name, long price, String brand, int warranty) {
        if (name == null || name.isBlank() || name.length() > 150 || brand == null || brand.isBlank() || brand.length() > 100
                || price <= 0 || price > 1_000_000_000L || warranty < 0 || warranty > 120)
            throw new BusinessException("Kiểm tra tên, thương hiệu, giá và thời hạn bảo hành.");
    }
}
