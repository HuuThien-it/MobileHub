package vn.edu.qnu.mobilehub.catalog;

import java.util.List;
import java.util.UUID;
import org.javamoney.moneta.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.salespointframework.catalog.Catalog;
import org.salespointframework.catalog.Product;
import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.useraccount.Password.UnencryptedPassword;
import org.salespointframework.useraccount.UserAccountManagement;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.inventory.InventoryService;
import vn.edu.qnu.mobilehub.order.HistoryService;
import vn.edu.qnu.mobilehub.sales.Cart;
import vn.edu.qnu.mobilehub.sales.CartService;
import vn.edu.qnu.mobilehub.sales.CheckoutService;
import vn.edu.qnu.mobilehub.shared.BusinessException;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductCatalogValidationTest {

    @Autowired UserAccountManagement users;
    @Autowired ProductService products;
    @Autowired Catalog<Product> catalog;
    @Autowired UniqueInventory<UniqueInventoryItem> uniqueInventory;
    @Autowired InventoryService inventory;
    @Autowired CartService carts;
    @Autowired CheckoutService checkout;
    @Autowired HistoryService history;
    @Autowired MockMvc mvc;

    String manager;
    String staff;

    private static String uid() {
        return UUID.randomUUID().toString();
    }

    private static String shortTag() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    @BeforeEach
    void setUpAccounts() {
        manager = "manager-cat-" + uid();
        staff = "staff-cat-" + uid();
        users.create(manager, UnencryptedPassword.of("Catalog-test-2026!"), Accounts.MANAGER);
        users.create(staff, UnencryptedPassword.of("Catalog-test-2026!"), Accounts.STAFF);
    }

    private ProductService.Row findRowAsManager(String productId) {
        return products.search("", true).stream()
                .filter(r -> r.id().equals(productId))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void fr03SearchBySkuAndNameCaseInsensitiveAndVisibilityByRole() throws Exception {
        String tag = shortTag();
        String activeSku = "IP16-" + tag;
        String inactiveSku = "S24U-" + tag;
        String activeName = "iPhone 16 Pro " + tag;
        String inactiveName = "Galaxy S24 Ultra " + tag;

        String activeId = products.create(manager, activeSku, activeName, 28_990_000L, "Apple", 12);
        String inactiveId = products.create(manager, inactiveSku, inactiveName, 25_990_000L, "Samsung", 12);
        products.discontinue(manager, inactiveId);

        // Tìm theo SKU không phân biệt hoa/thường
        assertTrue(products.search(activeSku.toLowerCase(), false).stream().anyMatch(r -> r.id().equals(activeId)));
        assertTrue(products.search(activeSku.toUpperCase(), true).stream().anyMatch(r -> r.id().equals(activeId)));

        // Tìm theo tên không phân biệt hoa/thường
        assertTrue(products.search(("iphone 16 pro " + tag).toLowerCase(), false).stream().anyMatch(r -> r.id().equals(activeId)));
        assertTrue(products.search(("GALAXY S24 ULTRA " + tag), true).stream().anyMatch(r -> r.id().equals(inactiveId)));

        // Từ khóa rỗng: STAFF chỉ thấy active = true, MANAGER thấy cả active = true và active = false
        List<ProductService.Row> staffAll = products.search("   ", false);
        assertTrue(staffAll.stream().anyMatch(r -> r.id().equals(activeId)));
        assertFalse(staffAll.stream().anyMatch(r -> r.id().equals(inactiveId)));

        List<ProductService.Row> managerAll = products.search("", true);
        assertTrue(managerAll.stream().anyMatch(r -> r.id().equals(activeId)));
        assertTrue(managerAll.stream().anyMatch(r -> r.id().equals(inactiveId)));

        // Từ khóa không tồn tại
        assertTrue(products.search("KHONG-TON-TAI-" + uid(), true).isEmpty());
        assertTrue(products.search("KHONG-TON-TAI-" + uid(), false).isEmpty());

        // Kiểm chứng trên HTTP GET /products cho STAFF và MANAGER
        mvc.perform(get("/products").param("q", tag).with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(activeSku)))
                .andExpect(content().string(not(containsString(inactiveSku))));

        mvc.perform(get("/products").param("q", tag).with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(activeSku)))
                .andExpect(content().string(containsString(inactiveSku)));
    }

    @Test
    void fr04SkuNormalizationZeroInitialStockDuplicateAndLengthBoundaries() throws Exception {
        // Chuẩn hóa SKU chữ thường có khoảng trắng "  mh-a01  " -> "MH-A01", tồn kho khởi tạo = 0
        String id = products.create(manager, "  mh-a01  ", "Điện thoại MH A01", 5_500_000L, "MobileHub", 12);
        ProductService.Row saved = findRowAsManager(id);
        assertEquals("MH-A01", saved.sku());
        assertEquals(0L, saved.stock());
        assertTrue(saved.active());
        assertEquals(0L, uniqueInventory.findByProductIdentifier(ProductIdentifier.of(id))
                .orElseThrow().getQuantity().getAmount().longValueExact());

        // Tạo trùng SKU (cả in hoa, chữ thường kèm khoảng trắng, và qua POST) bị từ chối
        assertThrows(BusinessException.class,
                () -> products.create(manager, "MH-A01", "Bản sao 1", 6_000_000L, "MobileHub", 12));
        assertThrows(BusinessException.class,
                () -> products.create(manager, "  mh-a01 ", "Bản sao 2", 6_000_000L, "MobileHub", 12));

        mvc.perform(post("/manage/products").with(user(manager).roles("MANAGER")).with(csrf())
                        .param("sku", "mh-a01")
                        .param("name", "Bản sao HTTP")
                        .param("brand", "MobileHub")
                        .param("price", "6000000")
                        .param("warranty", "12"))
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("error"));
        assertEquals(1, products.search("MH-A01", true).stream().filter(r -> r.sku().equals("MH-A01")).count());

        // SKU rỗng / khoảng trắng bị từ chối
        assertThrows(BusinessException.class,
                () -> products.create(manager, "   ", "Không có SKU", 1_000_000L, "MobileHub", 12));

        // Biên độ dài SKU: 50 ký tự hợp lệ, 51 ký tự bị từ chối
        String prefix = "SKU50-" + shortTag() + "-";
        String sku50 = prefix + "X".repeat(50 - prefix.length());
        String sku51 = sku50 + "Z";
        assertEquals(50, sku50.length());
        assertEquals(51, sku51.length());

        String id50 = products.create(manager, "  " + sku50.toLowerCase() + "  ", "Sản phẩm SKU 50", 2_000_000L, "MobileHub", 6);
        assertEquals(sku50, findRowAsManager(id50).sku());
        assertEquals(0L, findRowAsManager(id50).stock());

        assertThrows(BusinessException.class,
                () -> products.create(manager, sku51, "Sản phẩm SKU 51", 2_000_000L, "MobileHub", 6));
        assertTrue(products.search(sku51, true).isEmpty());
    }

    @Test
    void fr04SkuImmutableOnUpdateInHtmlAndBackend() throws Exception {
        String originalSku = "LOCK-" + shortTag();
        String id = products.create(manager, originalSku, "Sản phẩm gốc", 10_000_000L, "Apple", 12);

        // Giao diện HTML cho MANAGER hiển thị ô SKU ở chế độ readonly
        mvc.perform(get("/products").param("q", originalSku).with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"sku\"")))
                .andExpect(content().string(containsString("readonly")));

        // Gửi POST kèm SKU mới -> bị từ chối báo lỗi và SKU + dữ liệu trong DB giữ nguyên
        mvc.perform(post("/manage/products/" + id).with(user(manager).roles("MANAGER")).with(csrf())
                        .param("sku", "HACKED-" + shortTag())
                        .param("name", "Tên bị đổi kèm SKU giả")
                        .param("brand", "BrandKhac")
                        .param("price", "15000000")
                        .param("warranty", "24")
                        .param("active", "true"))
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("error"));

        ProductService.Row unchanged = findRowAsManager(id);
        assertEquals(originalSku, unchanged.sku());
        assertEquals("Sản phẩm gốc", unchanged.name());
        assertEquals(10_000_000L, unchanged.price());

        // Gửi POST chuẩn từ form (ô readonly gửi nguyên SKU gốc) -> cập nhật thông tin khác thành công, SKU không đổi
        mvc.perform(post("/manage/products/" + id).with(user(manager).roles("MANAGER")).with(csrf())
                        .param("sku", originalSku)
                        .param("name", "Sản phẩm đã sửa tên")
                        .param("brand", "Apple VN")
                        .param("price", "11000000")
                        .param("warranty", "24")
                        .param("active", "true"))
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("success"));

        ProductService.Row updated = findRowAsManager(id);
        assertEquals(originalSku, updated.sku());
        assertEquals("Sản phẩm đã sửa tên", updated.name());
        assertEquals("Apple VN", updated.brand());
        assertEquals(11_000_000L, updated.price());
        assertEquals(24, updated.warranty());
    }

    @Test
    void fr04FieldValidationBoundariesPreserveExistingData() throws Exception {
        String name150 = "N".repeat(150);
        String name151 = "N".repeat(151);
        String brand100 = "B".repeat(100);
        String brand101 = "B".repeat(101);

        // Đúng biên dưới (price = 1, warranty = 0) và biên độ dài tối đa (name = 150, brand = 100)
        String lowId = products.create(manager, "BND-LOW-" + shortTag(), name150, 1L, brand100, 0);
        ProductService.Row low = findRowAsManager(lowId);
        assertEquals(150, low.name().length());
        assertEquals(100, low.brand().length());
        assertEquals(1L, low.price());
        assertEquals(0, low.warranty());

        // Đúng biên trên (price = 1_000_000_000, warranty = 120) qua HTTP POST
        String highSku = "BND-HIGH-" + shortTag();
        mvc.perform(post("/manage/products").with(user(manager).roles("MANAGER")).with(csrf())
                        .param("sku", highSku)
                        .param("name", name150)
                        .param("brand", brand100)
                        .param("price", "1000000000")
                        .param("warranty", "120"))
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("success"));
        ProductService.Row high = products.search(highSku, true).getFirst();
        assertEquals(1_000_000_000L, high.price());
        assertEquals(120, high.warranty());

        // Ngoài biên khi tạo mới bị từ chối
        assertThrows(BusinessException.class, () -> products.create(manager, "BAD-N-" + shortTag(), name151, 100_000L, "Apple", 12));
        assertThrows(BusinessException.class, () -> products.create(manager, "BAD-N0-" + shortTag(), "   ", 100_000L, "Apple", 12));
        assertThrows(BusinessException.class, () -> products.create(manager, "BAD-B-" + shortTag(), "Tên hợp lệ", 100_000L, brand101, 12));
        assertThrows(BusinessException.class, () -> products.create(manager, "BAD-B0-" + shortTag(), "Tên hợp lệ", 100_000L, "  ", 12));
        assertThrows(BusinessException.class, () -> products.create(manager, "BAD-P0-" + shortTag(), "Tên hợp lệ", 0L, "Apple", 12));
        assertThrows(BusinessException.class, () -> products.create(manager, "BAD-PM-" + shortTag(), "Tên hợp lệ", -1L, "Apple", 12));
        assertThrows(BusinessException.class, () -> products.create(manager, "BAD-PH-" + shortTag(), "Tên hợp lệ", 1_000_000_001L, "Apple", 12));
        assertThrows(BusinessException.class, () -> products.create(manager, "BAD-WM-" + shortTag(), "Tên hợp lệ", 100_000L, "Apple", -1));
        assertThrows(BusinessException.class, () -> products.create(manager, "BAD-WH-" + shortTag(), "Tên hợp lệ", 100_000L, "Apple", 121));

        // Số lẻ / thập phân / rỗng / tràn số qua HTTP POST khi tạo mới
        String decimalCreateSku = "BAD-DEC-" + shortTag();
        for (String badPrice : List.of("0", "-1", "100000.5", "99999,99", "", "1000000001", "999999999999999999999")) {
            mvc.perform(post("/manage/products").with(user(manager).roles("MANAGER")).with(csrf())
                            .param("sku", decimalCreateSku)
                            .param("name", "Tên hợp lệ")
                            .param("brand", "Apple")
                            .param("price", badPrice)
                            .param("warranty", "12"))
                    .andExpect(redirectedUrl("/products"))
                    .andExpect(flash().attributeExists("error"));
        }
        for (String badWarranty : List.of("-1", "121", "12.5", "6,5", "", "999999999999999")) {
            mvc.perform(post("/manage/products").with(user(manager).roles("MANAGER")).with(csrf())
                            .param("sku", decimalCreateSku)
                            .param("name", "Tên hợp lệ")
                            .param("brand", "Apple")
                            .param("price", "100000")
                            .param("warranty", badWarranty))
                    .andExpect(redirectedUrl("/products"))
                    .andExpect(flash().attributeExists("error"));
        }
        assertTrue(products.search(decimalCreateSku, true).isEmpty());

        // Ngoài biên khi cập nhật (update) phải từ chối và giữ nguyên dữ liệu cũ
        String targetSku = "UPD-SAFE-" + shortTag();
        String targetId = products.create(manager, targetSku, "Tên chuẩn ban đầu", 500_000L, "Samsung", 18);

        List<String[]> invalidUpdates = List.of(
                new String[]{name151, "Samsung", "500000", "18"},
                new String[]{"   ", "Samsung", "500000", "18"},
                new String[]{"Tên chuẩn ban đầu", brand101, "500000", "18"},
                new String[]{"Tên chuẩn ban đầu", "   ", "500000", "18"},
                new String[]{"Tên chuẩn ban đầu", "Samsung", "0", "18"},
                new String[]{"Tên chuẩn ban đầu", "Samsung", "-1", "18"},
                new String[]{"Tên chuẩn ban đầu", "Samsung", "125000.75", "18"},
                new String[]{"Tên chuẩn ban đầu", "Samsung", "1000000001", "18"},
                new String[]{"Tên chuẩn ban đầu", "Samsung", "500000", "-1"},
                new String[]{"Tên chuẩn ban đầu", "Samsung", "500000", "121"},
                new String[]{"Tên chuẩn ban đầu", "Samsung", "500000", "12.5"}
        );
        for (String[] attempt : invalidUpdates) {
            mvc.perform(post("/manage/products/" + targetId).with(user(manager).roles("MANAGER")).with(csrf())
                            .param("name", attempt[0])
                            .param("brand", attempt[1])
                            .param("price", attempt[2])
                            .param("warranty", attempt[3])
                            .param("active", "true"))
                    .andExpect(redirectedUrl("/products"))
                    .andExpect(flash().attributeExists("error"));
        }

        ProductService.Row preserved = findRowAsManager(targetId);
        assertEquals(targetSku, preserved.sku());
        assertEquals("Tên chuẩn ban đầu", preserved.name());
        assertEquals("Samsung", preserved.brand());
        assertEquals(500_000L, preserved.price());
        assertEquals(18, preserved.warranty());
        assertTrue(preserved.active());
    }

    @Test
    void fr04LifecycleDiscontinueReactivateAndHistoricalOrderIntegrity() throws Exception {
        String sku = "LIFE-" + shortTag();
        String productId = products.create(manager, sku, "Tai nghe chuẩn", 100_000L, "Sony", 12);
        inventory.replenish(manager, uid(), productId, 5L);

        // STAFF bán 2 sản phẩm ở mức giá 100_000 VND -> tồn kho còn 3
        Cart cart = new Cart();
        carts.change(staff,cart, productId, 2, true);
        CartService.Quote firstQuote = carts.quote(staff,"catalog-fixture",cart);
        assertEquals(200_000L, firstQuote.total());
        String orderId = checkout.confirm(staff,"catalog-fixture",firstQuote.id(),firstQuote.id(),cart,firstQuote,false).orderId();
        assertEquals(3L, findRowAsManager(productId).stock());

        // Tạo sẵn một báo giá khác trước khi ngừng bán để kiểm chứng chặn thanh toán sau khi ngừng bán
        Cart pendingCart = new Cart();
        carts.change(staff,pendingCart, productId, 1, true);
        CartService.Quote staleQuote = carts.quote(staff,"catalog-fixture",pendingCart);

        // Ngừng bán (discontinue) qua endpoint POST -> active = false, không xóa vật lý
        mvc.perform(post("/manage/products/" + productId + "/discontinue")
                        .with(user(manager).roles("MANAGER")).with(csrf()))
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("success"));

        assertTrue(catalog.findById(ProductIdentifier.of(productId)).isPresent());
        ProductService.Row afterDiscontinue = findRowAsManager(productId);
        assertFalse(afterDiscontinue.active());
        assertEquals(sku, afterDiscontinue.sku());
        assertEquals(3L, afterDiscontinue.stock());

        // Ẩn khỏi STAFF và không cho bán hoặc nhập mới khi active = false
        assertTrue(products.search(sku, false).isEmpty());
        assertThrows(BusinessException.class, () -> carts.change(staff,new Cart(), productId, 1, true));
        assertThrows(BusinessException.class, () -> checkout.confirm(staff,"catalog-fixture",staleQuote.id(),staleQuote.id(),pendingCart,staleQuote,false));
        assertThrows(BusinessException.class, () -> inventory.replenish(manager, uid(), productId, 2L));
        assertEquals(3L, findRowAsManager(productId).stock());

        // Kích hoạt lại (reactivate) qua endpoint POST -> active = true, hiện lại cho STAFF, giữ nguyên SKU & tồn kho
        mvc.perform(post("/manage/products/" + productId + "/reactivate")
                        .with(user(manager).roles("MANAGER")).with(csrf()))
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("success"));

        List<ProductService.Row> visibleToStaff = products.search(sku, false);
        assertEquals(1, visibleToStaff.size());
        assertTrue(visibleToStaff.getFirst().active());
        assertEquals(sku, visibleToStaff.getFirst().sku());
        assertEquals(3L, visibleToStaff.getFirst().stock());

        // Đổi giá từ 100_000 lên 120_000 (và đổi tên) không làm thay đổi đơn hàng lịch sử (BR-08)
        products.update(manager, productId, "Tai nghe bản mới", 120_000L, "Sony", 24, true);
        HistoryService.Row historicalOrder = history.detail(staff, orderId);
        assertEquals(200_000L, historicalOrder.total());
        assertTrue(historicalOrder.lines().stream().anyMatch(line ->
                line.productId().equals(productId)
                        && line.name().equals("Tai nghe chuẩn")
                        && line.unitPrice() == 100_000L
                        && line.quantity() == 2L
                        && line.subtotal() == 200_000L));
    }

    @Test
    void fr02StaffDirectPostToAllWriteEndpointsReturns403AndPreservesData() throws Exception {
        String activeSku = "SEC-ACT-" + shortTag();
        String inactiveSku = "SEC-INA-" + shortTag();
        String activeId = products.create(manager, activeSku, "Máy đang bán", 8_000_000L, "Xiaomi", 12);
        String inactiveId = products.create(manager, inactiveSku, "Máy ngừng bán", 7_000_000L, "Xiaomi", 12);
        products.discontinue(manager, inactiveId);

        String forbiddenCreateSku = "SEC-NEW-" + shortTag();

        // 1. POST create -> 403
        mvc.perform(post("/manage/products").with(user(staff).roles("STAFF")).with(csrf())
                        .param("sku", forbiddenCreateSku)
                        .param("name", "Tạo trái phép")
                        .param("brand", "Xiaomi")
                        .param("price", "5000000")
                        .param("warranty", "12"))
                .andExpect(status().isForbidden());

        // 2. POST update -> 403
        mvc.perform(post("/manage/products/" + activeId).with(user(staff).roles("STAFF")).with(csrf())
                        .param("name", "Sửa trái phép")
                        .param("brand", "Hacked")
                        .param("price", "1000")
                        .param("warranty", "0")
                        .param("active", "false"))
                .andExpect(status().isForbidden());

        // 3. POST discontinue -> 403
        mvc.perform(post("/manage/products/" + activeId + "/discontinue")
                        .with(user(staff).roles("STAFF")).with(csrf()))
                .andExpect(status().isForbidden());

        // 4. POST reactivate -> 403
        mvc.perform(post("/manage/products/" + inactiveId + "/reactivate")
                        .with(user(staff).roles("STAFF")).with(csrf()))
                .andExpect(status().isForbidden());

        // Kiểm chứng thêm ở tầng Service: STAFF gọi trực tiếp đều bị chặn AccessDeniedException
        assertThrows(AccessDeniedException.class,
                () -> products.create(staff, forbiddenCreateSku, "Tạo trái phép", 5_000_000L, "Xiaomi", 12));
        assertThrows(AccessDeniedException.class,
                () -> products.update(staff, activeId, "Sửa trái phép", 1_000L, "Hacked", 0, false));
        assertThrows(AccessDeniedException.class,
                () -> products.discontinue(staff, activeId));
        assertThrows(AccessDeniedException.class,
                () -> products.reactivate(staff, inactiveId));

        // Dữ liệu trong DB hoàn toàn không thay đổi
        assertTrue(products.search(forbiddenCreateSku, true).isEmpty());
        ProductService.Row activeRow = findRowAsManager(activeId);
        assertEquals("Máy đang bán", activeRow.name());
        assertEquals("Xiaomi", activeRow.brand());
        assertEquals(8_000_000L, activeRow.price());
        assertEquals(12, activeRow.warranty());
        assertTrue(activeRow.active());

        ProductService.Row inactiveRow = findRowAsManager(inactiveId);
        assertFalse(inactiveRow.active());
    }

    @Test
    void fr04UpdateAlwaysPreservesActiveEvenWithInjectedActiveParam() throws Exception {
        String inactiveSku = "KEEP-OFF-" + shortTag();
        String inactiveId = products.create(manager, inactiveSku, "Máy ngừng bán gốc", 6_000_000L, "Nokia", 12);
        products.discontinue(manager, inactiveId);
        assertFalse(findRowAsManager(inactiveId).active());

        // Giao diện form sửa (UI-02B) không còn select/checkbox name="active", và form đổi trạng thái có confirm()
        mvc.perform(get("/products").param("q", inactiveSku).with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("name=\"active\""))))
                .andExpect(content().string(containsString("confirm(")));

        // 1. POST update trên sản phẩm đang ngừng bán (active = false) kèm tham số giả active=true -> vẫn giữ active = false
        mvc.perform(post("/manage/products/" + inactiveId).with(user(manager).roles("MANAGER")).with(csrf())
                        .param("name", "Máy ngừng bán đã sửa giá")
                        .param("brand", "Nokia HMD")
                        .param("price", "5500000")
                        .param("warranty", "18")
                        .param("active", "true"))
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("success"));

        ProductService.Row stillInactive = findRowAsManager(inactiveId);
        assertFalse(stillInactive.active());
        assertEquals("Máy ngừng bán đã sửa giá", stillInactive.name());
        assertEquals("Nokia HMD", stillInactive.brand());
        assertEquals(5_500_000L, stillInactive.price());
        assertEquals(18, stillInactive.warranty());
        assertTrue(products.search(inactiveSku, false).isEmpty());

        // 2. POST update trên sản phẩm đang bán (active = true) kèm tham số giả active=false -> vẫn giữ active = true
        String activeSku = "KEEP-ON-" + shortTag();
        String activeId = products.create(manager, activeSku, "Máy đang bán gốc", 9_000_000L, "Oppo", 12);
        assertTrue(findRowAsManager(activeId).active());

        mvc.perform(post("/manage/products/" + activeId).with(user(manager).roles("MANAGER")).with(csrf())
                        .param("name", "Máy đang bán đã sửa giá")
                        .param("brand", "Oppo VN")
                        .param("price", "8800000")
                        .param("warranty", "24")
                        .param("active", "false"))
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("success"));

        ProductService.Row stillActive = findRowAsManager(activeId);
        assertTrue(stillActive.active());
        assertEquals("Máy đang bán đã sửa giá", stillActive.name());
        assertEquals("Oppo VN", stillActive.brand());
        assertEquals(8_800_000L, stillActive.price());
        assertEquals(24, stillActive.warranty());

        // 3. Đổi trạng thái chỉ đi qua 2 endpoint riêng discontinue / reactivate và vẫn chặn STAFF (403)
        mvc.perform(post("/manage/products/" + activeId + "/discontinue")
                        .with(user(staff).roles("STAFF")).with(csrf()))
                .andExpect(status().isForbidden());
        assertTrue(findRowAsManager(activeId).active());

        mvc.perform(post("/manage/products/" + activeId + "/discontinue")
                        .with(user(manager).roles("MANAGER")).with(csrf()))
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("success"));
        assertFalse(findRowAsManager(activeId).active());

        mvc.perform(post("/manage/products/" + activeId + "/reactivate")
                        .with(user(staff).roles("STAFF")).with(csrf()))
                .andExpect(status().isForbidden());
        assertFalse(findRowAsManager(activeId).active());

        mvc.perform(post("/manage/products/" + activeId + "/reactivate")
                        .with(user(manager).roles("MANAGER")).with(csrf()))
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("success"));
        assertTrue(findRowAsManager(activeId).active());
    }

    @Test
    void fr03StatusFilterAllActiveInactiveCombinedWithKeywordAndStaffGuard() throws Exception {
        String tag = "FLT" + shortTag();
        String activeSku = tag + "-ACT";
        String inactiveSku = tag + "-INA";
        String otherSku = "OTHER-" + shortTag();

        products.create(manager, activeSku, "Điện thoại đang bán " + tag, 12_000_000L, "Apple", 12);
        String inactiveId = products.create(manager, inactiveSku, "Điện thoại ngừng bán " + tag, 10_000_000L, "Samsung", 12);
        products.create(manager, otherSku, "Phụ kiện khác nhóm", 500_000L, "Anker", 6);
        products.discontinue(manager, inactiveId);

        // MANAGER lọc Tất cả (ALL) kết hợp từ khóa
        mvc.perform(get("/products").param("q", tag).param("status", "ALL").with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tất cả")))
                .andExpect(content().string(containsString("Đang kinh doanh")))
                .andExpect(content().string(containsString("Ngừng kinh doanh")))
                .andExpect(content().string(containsString(activeSku)))
                .andExpect(content().string(containsString(inactiveSku)))
                .andExpect(content().string(not(containsString(otherSku))));

        // MANAGER lọc Đang kinh doanh (ACTIVE) kết hợp từ khóa
        mvc.perform(get("/products").param("q", tag).param("status", "ACTIVE").with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(activeSku)))
                .andExpect(content().string(not(containsString(inactiveSku))));

        // MANAGER lọc Ngừng kinh doanh (INACTIVE) kết hợp từ khóa
        mvc.perform(get("/products").param("q", tag).param("status", "INACTIVE").with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(activeSku))))
                .andExpect(content().string(containsString(inactiveSku)));

        // STAFF vẫn chỉ thấy sản phẩm đang bán dù truyền status=ALL hay cố tình truyền status=INACTIVE
        mvc.perform(get("/products").param("q", tag).param("status", "ALL").with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(activeSku)))
                .andExpect(content().string(not(containsString(inactiveSku))));

        mvc.perform(get("/products").param("q", tag).param("status", "INACTIVE").with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(activeSku))))
                .andExpect(content().string(not(containsString(inactiveSku))))
                .andExpect(content().string(containsString("Không tìm thấy sản phẩm.")));
    }

    @Test
    void fr03StockLookupDistinguishesZeroStockFromMissingInventoryItem() throws Exception {
        // 1. Sản phẩm có UniqueInventoryItem hợp lệ với quantity == 0 -> hiển thị "Hết hàng (0)"
        String zeroSku = "ZERO-STK-" + shortTag();
        String zeroId = products.create(manager, zeroSku, "Máy hết hàng chuẩn", 4_500_000L, "Realme", 12);
        MobileProduct zeroProduct = products.require(zeroId);

        assertTrue(products.findStock(zeroProduct).isPresent());
        ProductService.Row zeroRow = findRowAsManager(zeroId);
        assertFalse(zeroRow.missingStock());
        assertEquals(0L, zeroRow.stock());

        mvc.perform(get("/products").param("q", zeroSku).with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Hết hàng (0)")))
                .andExpect(content().string(not(containsString("Thiếu mục tồn kho"))));

        // 2. Sản phẩm bị thiếu UniqueInventoryItem (Optional.empty) -> không gán 0, không tự tạo mục tồn, hiển thị "Thiếu mục tồn kho"
        String missingSku = "NO-INV-" + shortTag();
        MobileProduct orphan = catalog.save(new MobileProduct(missingSku, "Máy lỗi thiếu mục tồn", Money.of(7_000_000L, "VND"), "Asus", 12));

        assertTrue(products.findStock(orphan).isEmpty());
        ProductService.Row missingRow = findRowAsManager(orphan.getId().toString());
        assertTrue(missingRow.missingStock());
        assertNull(missingRow.stock());

        mvc.perform(get("/products").param("q", missingSku).with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Thiếu mục tồn kho")))
                .andExpect(content().string(not(containsString("Hết hàng (0)"))));

        mvc.perform(get("/products").param("q", missingSku).with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Thiếu mục tồn kho")))
                .andExpect(content().string(not(containsString("Thêm vào giỏ"))));

        // Xác nhận sau khi tra cứu vẫn tuyệt đối KHÔNG tự tạo bản ghi UniqueInventoryItem giả trong DB
        assertTrue(uniqueInventory.findByProductIdentifier(orphan.getId()).isEmpty());
    }

    @Test
    void ex04BrandFilterCaseInsensitiveCombinedWithKeywordStatusAndStaffRole() throws Exception {
        String tag = "EX04" + shortTag();
        String appleActiveSku = tag + "-AP-PRO";
        String appleInactiveSku = tag + "-AP-MINI";
        String samsungActiveSku = tag + "-SS-ULTRA";
        String secretInactiveBrand = "ExclusiveInactive-" + tag;
        String secretInactiveSku = tag + "-SEC-OFF";

        String appleBrand = "Apple-" + tag;
        String samsungBrand = "Samsung-" + tag;

        products.create(manager, appleActiveSku, "iPhone 16 Pro " + tag, 28_000_000L, appleBrand, 12);
        String appleInactiveId = products.create(manager, appleInactiveSku, "iPhone 13 Mini " + tag, 14_000_000L, appleBrand, 12);
        products.create(manager, samsungActiveSku, "Galaxy S24 Ultra " + tag, 26_000_000L, samsungBrand, 12);
        String secretInactiveId = products.create(manager, secretInactiveSku, "Máy hãng ngừng bán " + tag, 9_000_000L, secretInactiveBrand, 12);

        products.discontinue(manager, appleInactiveId);
        products.discontinue(manager, secretInactiveId);

        // 1. Lọc theo hãng không phân biệt chữ hoa/thường và tự cắt khoảng trắng thừa ("apple...", "APPLE...", "  Samsung... ")
        assertEquals(2, products.search("", appleBrand.toLowerCase(), true, ProductService.StatusFilter.ALL).size());
        assertEquals(2, products.search("", appleBrand.toUpperCase(), true, ProductService.StatusFilter.ALL).size());
        assertEquals(1, products.search("", "  " + samsungBrand.toLowerCase() + "  ", true, ProductService.StatusFilter.ALL).size());

        mvc.perform(get("/products")
                        .param("brand", "  " + samsungBrand.toUpperCase() + " ")
                        .with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("brand", samsungBrand.toUpperCase()))
                .andExpect(content().string(containsString("name=\"brand\"")))
                .andExpect(content().string(containsString("value=\"" + samsungBrand.toUpperCase() + "\"")))
                .andExpect(content().string(containsString(samsungActiveSku)))
                .andExpect(content().string(not(containsString(appleActiveSku))));

        // 2. Kết hợp đồng thời (AND): hãng + từ khóa tên/SKU + trạng thái (ALL / ACTIVE / INACTIVE)
        mvc.perform(get("/products")
                        .param("q", "iphone")
                        .param("brand", appleBrand.toLowerCase())
                        .param("status", "ACTIVE")
                        .with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("q", "iphone"))
                .andExpect(model().attribute("brand", appleBrand.toLowerCase()))
                .andExpect(model().attribute("status", "ACTIVE"))
                .andExpect(content().string(containsString(appleActiveSku)))
                .andExpect(content().string(not(containsString(appleInactiveSku))))
                .andExpect(content().string(not(containsString(samsungActiveSku))));

        mvc.perform(get("/products")
                        .param("q", tag)
                        .param("brand", appleBrand.toUpperCase())
                        .param("status", "INACTIVE")
                        .with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(appleInactiveSku)))
                .andExpect(content().string(not(containsString(appleActiveSku))))
                .andExpect(content().string(not(containsString(secretInactiveSku))));

        // 3. STAFF lọc theo hãng chỉ thấy sản phẩm đang bán (và danh sách gợi ý hãng cũng không lộ hãng chỉ có SP ngừng bán)
        mvc.perform(get("/products")
                        .param("brand", appleBrand.toLowerCase())
                        .with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(appleActiveSku)))
                .andExpect(content().string(not(containsString(appleInactiveSku))))
                .andExpect(content().string(not(containsString(secretInactiveBrand))));

        mvc.perform(get("/products")
                        .param("brand", secretInactiveBrand)
                        .with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(secretInactiveSku))))
                .andExpect(content().string(containsString("Không tìm thấy sản phẩm.")));

        // 4. Hãng không tồn tại trả về danh sách rỗng an toàn (HTTP 200, không lỗi 500) và có liên kết Xóa lọc về /products
        mvc.perform(get("/products")
                        .param("brand", "Hang-Khong-Ton-Tai-" + uid())
                        .with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Không tìm thấy sản phẩm.")))
                .andExpect(content().string(containsString("href=\"/products\"")));
    }

    @Test
    void ex04BrandFilterEdgeCasesSubstringBlankStaffSuggestionsAndInactiveGuard() throws Exception {
        String tag = "EDG" + shortTag();
        String appleBrand = "Apple-" + tag;
        String samsungFullBrand = "Samsung Electronics-" + tag;
        String inactiveOnlyBrand = "DiscontinuedBrand-" + tag;

        String appleActiveSku = tag + "-AP1";
        String appleInactiveSku = tag + "-AP2";
        String samsungActiveSku = tag + "-SS1";
        String inactiveOnlySku = tag + "-OFF1";

        products.create(manager, appleActiveSku, "iPhone 16 " + tag, 22_000_000L, appleBrand, 12);
        // Tạo thêm SP cùng hãng khác kiểu hoa/thường rồi ngừng bán để kiểm tra cả khử trùng gợi ý và chặn STAFF
        String appleInactiveId = products.create(manager, appleInactiveSku, "iPhone SE " + tag, 11_000_000L, appleBrand.toUpperCase(), 12);
        products.create(manager, samsungActiveSku, "Galaxy Z Flip " + tag, 23_000_000L, samsungFullBrand, 12);
        String inactiveOnlyId = products.create(manager, inactiveOnlySku, "Điện thoại ngừng bán " + tag, 6_000_000L, inactiveOnlyBrand, 12);

        products.discontinue(manager, appleInactiveId);
        products.discontinue(manager, inactiveOnlyId);

        // 1. Biên khoảng trắng đầu/cuối ("  Apple-...  ") và chữ hoa/thường hỗn hợp ("aPpLe-...")
        String mixedCaseApple = "  aPpLe-" + tag.toLowerCase() + "  ";
        List<ProductService.Row> mixedManagerRows = products.search("", mixedCaseApple, true, ProductService.StatusFilter.ALL);
        assertEquals(2, mixedManagerRows.size());

        mvc.perform(get("/products").param("brand", mixedCaseApple).with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("brand", mixedCaseApple.trim()))
                .andExpect(content().string(containsString(appleActiveSku)))
                .andExpect(content().string(not(containsString(appleInactiveSku))));

        // 2. Chuỗi rỗng "" và chuỗi toàn khoảng trắng "   " không làm lọc sai kết quả
        assertEquals(4, products.search(tag, "", true, ProductService.StatusFilter.ALL).size());
        assertEquals(4, products.search(tag, "    ", true, ProductService.StatusFilter.ALL).size());
        assertEquals(2, products.search(tag, "   ", false, ProductService.StatusFilter.ALL).size());

        mvc.perform(get("/products").param("q", tag).param("brand", "   ").with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("brand", ""))
                .andExpect(content().string(containsString(appleActiveSku)))
                .andExpect(content().string(containsString(appleInactiveSku)))
                .andExpect(content().string(containsString(samsungActiveSku)))
                .andExpect(content().string(containsString(inactiveOnlySku)));

        // 3. Quy tắc contains (chuỗi con không phân biệt hoa/thường) và hãng không tồn tại
        String subQuery = "  eLeCtRoNiCs-" + tag.toLowerCase() + " ";
        List<ProductService.Row> subMatches = products.search("", subQuery, true, ProductService.StatusFilter.ALL);
        assertEquals(1, subMatches.size());
        assertEquals(samsungActiveSku, subMatches.getFirst().sku());

        mvc.perform(get("/products").param("brand", subQuery).with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(samsungActiveSku)))
                .andExpect(content().string(not(containsString(appleActiveSku))));

        assertTrue(products.search("", "KhongCoHangNay-" + uid(), true, ProductService.StatusFilter.ALL).isEmpty());
        mvc.perform(get("/products").param("brand", "KhongCoHangNay-" + uid()).with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Không tìm thấy sản phẩm.")));

        // 4. Danh sách gợi ý hãng (availableBrands & <datalist>) của STAFF không lộ hãng chỉ có SP ngừng bán
        List<String> managerBrands = products.availableBrands(true);
        List<String> staffBrands = products.availableBrands(false);
        assertTrue(managerBrands.stream().anyMatch(b -> b.equalsIgnoreCase(inactiveOnlyBrand)));
        assertEquals(1, managerBrands.stream().filter(b -> b.equalsIgnoreCase(appleBrand)).count());
        assertTrue(staffBrands.stream().anyMatch(b -> b.equalsIgnoreCase(appleBrand)));
        assertTrue(staffBrands.stream().anyMatch(b -> b.equalsIgnoreCase(samsungFullBrand)));
        assertFalse(staffBrands.stream().anyMatch(b -> b.equalsIgnoreCase(inactiveOnlyBrand)));

        mvc.perform(get("/products").with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"" + appleBrand + "\"")))
                .andExpect(content().string(not(containsString(inactiveOnlyBrand))));

        // 5. STAFF truyền thẳng status=INACTIVE trên URL (kèm hoặc không kèm brand) vẫn bị chặn, không lộ SP ngừng bán
        mvc.perform(get("/products")
                        .param("brand", appleBrand)
                        .param("status", "INACTIVE")
                        .with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(appleInactiveSku))))
                .andExpect(content().string(not(containsString(appleActiveSku))))
                .andExpect(content().string(containsString("Không tìm thấy sản phẩm.")));

        mvc.perform(get("/products")
                        .param("brand", inactiveOnlyBrand)
                        .param("status", "INACTIVE")
                        .with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(inactiveOnlySku))))
                .andExpect(content().string(containsString("Không tìm thấy sản phẩm.")));
    }
}
