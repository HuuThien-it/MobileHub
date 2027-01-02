package vn.edu.qnu.mobilehub.catalog;

import java.util.Locale;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import javax.money.MonetaryAmount;
import org.salespointframework.catalog.Product;

@Entity
public class MobileProduct extends Product {
    @Column(unique = true, updatable = false, length = 50) private String sku;
    @Column(length = 100) private String brand;
    private int warrantyMonths;
    private boolean active;
    protected MobileProduct() {}
    public MobileProduct(String sku, String name, MonetaryAmount price, String brand, int warrantyMonths) {
        super(name, price);
        this.sku = sku == null ? null : sku.strip().trim().toUpperCase(Locale.ROOT);
        this.brand = brand;
        this.warrantyMonths = warrantyMonths;
        this.active = true;
    }
    public void updateInfo(String name, MonetaryAmount price, String brand, int warrantyMonths) {
        setName(name); setPrice(price); this.brand = brand; this.warrantyMonths = warrantyMonths;
    }
    public void update(String name, MonetaryAmount price, String brand, int warrantyMonths, boolean active) {
        updateInfo(name, price, brand, warrantyMonths); this.active = active;
    }
    public void discontinue() { this.active = false; }
    public void reactivate() { this.active = true; }
    public String getSku() { return sku; }
    public String getBrand() { return brand; }
    public int getWarrantyMonths() { return warrantyMonths; }
    public boolean isActive() { return active; }
}
