package vn.edu.qnu.mobilehub.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import javax.money.MonetaryAmount;
import org.salespointframework.catalog.Product;

@Entity
public class MobileProduct extends Product {
    @Column(unique=true, length=50) private String sku;
    @Column(length=100) private String brand;
    private int warrantyMonths;
    private boolean active;
    protected MobileProduct() {}
    public MobileProduct(String sku, String name, MonetaryAmount price, String brand, int warrantyMonths) {
        super(name, price);
        this.sku = sku; this.brand = brand; this.warrantyMonths = warrantyMonths; this.active = true;
    }
    public void update(String name, MonetaryAmount price, String brand, int warrantyMonths, boolean active) {
        setName(name); setPrice(price); this.brand = brand; this.warrantyMonths = warrantyMonths; this.active = active;
    }
    public String getSku() { return sku; }
    public String getBrand() { return brand; }
    public int getWarrantyMonths() { return warrantyMonths; }
    public boolean isActive() { return active; }
}
