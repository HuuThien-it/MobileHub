package vn.edu.qnu.mobilehub;

import java.util.List;
import java.util.Locale;
import vn.edu.qnu.mobilehub.sales.snapshot.OrderLineSnapshotRepository;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.salespointframework.useraccount.UserAccountManagement;
import org.salespointframework.useraccount.Password.UnencryptedPassword;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;

import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.order.HistoryService;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.inventory.InventoryService;
import vn.edu.qnu.mobilehub.sales.Cart;
import vn.edu.qnu.mobilehub.sales.CartService;
import vn.edu.qnu.mobilehub.sales.CheckoutService;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountHistoryTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserAccountManagement users;

    @Autowired
    ProductService products;

    @Autowired
    InventoryService inventory;

    @Autowired
    CartService carts;

    @Autowired
    CheckoutService checkout;

    private String manager;
    private String staff;
    private String otherStaff;

    private static final String PASSWORD = "Test-only-2026!";

    @BeforeEach
    void setup() {

        manager = "nhan-manager-" + UUID.randomUUID();
        staff = "nhan-staff-" + UUID.randomUUID();
        otherStaff = "nhan-other-" + UUID.randomUUID();

        users.create(manager,
                UnencryptedPassword.of(PASSWORD),
                Accounts.MANAGER);

        users.create(staff,
                UnencryptedPassword.of(PASSWORD),
                Accounts.STAFF);

        users.create(otherStaff,
                UnencryptedPassword.of(PASSWORD),
                Accounts.STAFF);
    }

    // FR-01: Đăng nhập sai mật khẩu
    @Test
    void invalidLogin() throws Exception {

        mvc.perform(formLogin("/login")
                .user(manager)
                .password("wrong-password"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    // FR-02: Quản lý không được truy cập giỏ hàng
    @Test
    void managerCannotAccessCart() throws Exception {

        mvc.perform(get("/cart")
                .with(user(manager).roles("MANAGER")))
                .andExpect(status().isForbidden());
    }

    // FR-12: Hiển thị thông báo khi không tìm thấy đơn
    @Test
    void orderNotFound() throws Exception {

        mvc.perform(get("/orders/" + UUID.randomUUID())
                .with(user(manager).roles("MANAGER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/orders"))
                .andExpect(flash().attribute(
                        "error", "Không tìm thấy đơn hàng."));
    }

    // FR-12: Nhân viên không được xem đơn của người khác
    @Test
    void staffCannotViewOtherOrder() throws Exception {

        String productId = products.create(
                manager,
                "SKU-" + UUID.randomUUID(),
                "Cáp sạc kiểm thử",
                100000,
                "MobileHub",
                12
        );

        inventory.replenish(
                manager,
                UUID.randomUUID().toString(),
                productId,
                5
        );

        Cart cart = new Cart();

        carts.change(staff, cart, productId, 1, true);

        var quote = carts.quote(staff, "history-fixture", cart);

        String orderId = checkout.confirm(
                staff, "history-fixture", quote.id(), quote.id(), cart, quote, false).orderId();

        // Nhân viên khác không được xem
        mvc.perform(get("/orders/" + orderId)
                .with(user(otherStaff).roles("STAFF")))
                .andExpect(status().isForbidden());

        // Nhân viên bán hàng được xem đơn của mình
        mvc.perform(get("/orders/" + orderId)
                .with(user(staff).roles("STAFF")))
                .andExpect(status().isOk());

        // Quản lý được xem đơn hàng
        mvc.perform(get("/orders/" + orderId)
                .with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk());
    }

    // FR-12: Kiểm tra định dạng ngày giờ
    @Test
    void formatOrderDate() {

        var row = new HistoryService.Row(
                "order-test",
                "staff-test",
                "2026-12-29T15:45:05.666315",
                250000,
                List.of()
        );

        assertEquals(
                "29/12/2026 15:45:05",
                row.formattedDate()
        );
    }

    // FR-01: Đăng nhập thật và hủy phiên sau đăng xuất.
    @Test
    void logoutInvalidatesSessionAndProtectsHistory() throws Exception {
        var login = mvc.perform(formLogin("/login")
                .user(manager).password(PASSWORD))
                .andExpect(authenticated().withUsername(manager))
                .andExpect(redirectedUrl("/products"))
                .andReturn();

        var session = (MockHttpSession) login.getRequest().getSession(false);
        assertNotNull(session);
        mvc.perform(get("/orders").session(session))
                .andExpect(status().isOk());

        mvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(unauthenticated());
        assertTrue(session.isInvalid());

        mvc.perform(get("/orders"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"))
                .andExpect(unauthenticated());
    }

    // FR-12: Giá và tên tại lúc bán không đổi trên giao diện lịch sử.
    @Test
    void historicalPriceIsPreservedInHistoryPages() throws Exception {
        String sku = "SKU-" + UUID.randomUUID();
        String productId = products.create(manager,
                sku,
                "Cap sac lich su ban dau", 100000, "MobileHub", 12);
        inventory.replenish(manager, UUID.randomUUID().toString(),
                productId, 5);

        Cart cart = new Cart();
        carts.change(staff, cart, productId, 2, true);
        var quote = carts.quote(staff, "history-fixture", cart);
        String orderId = checkout.confirm(staff, "history-fixture", quote.id(), quote.id(), cart, quote, false).orderId();

        products.update(manager, productId,
                "Cap sac da doi ten", 120000, "MobileHub", 12);
        products.discontinue(manager, productId);

        mvc.perform(get("/orders/" + orderId)
                .with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(view().name("order"))
                .andExpect(content().string(containsString(sku.toUpperCase(Locale.ROOT))))
                .andExpect(content().string(containsString("Cap sac lich su ban dau")))
                .andExpect(content().string(not(containsString("Cap sac da doi ten"))))
                .andExpect(content().string(containsString("100.000")))
                .andExpect(content().string(containsString("200.000")))
                .andExpect(content().string(not(containsString("120.000"))));

        mvc.perform(get("/orders")
                .with(user(staff).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(view().name("orders"))
                .andExpect(content().string(containsString(orderId)))
                .andExpect(content().string(containsString("200.000")));
    }
    @Autowired OrderLineSnapshotRepository snapshots;
    @Autowired jakarta.persistence.EntityManager em;
    @Autowired org.springframework.transaction.support.TransactionTemplate transactions;

    @Test
    void missingSnapshotIsDataErrorAndDoesNotBypassAuthorization() throws Exception {
        String productId = products.create(manager, "SKU-" + UUID.randomUUID(),
                "Snapshot missing test", 100000, "MobileHub", 12);
        inventory.replenish(manager, UUID.randomUUID().toString(), productId, 5);
        Cart cart = new Cart();
        carts.change(staff, cart, productId, 1, true);
        var quote = carts.quote(staff, "history-fixture", cart);
        String orderId = checkout.confirm(staff, "history-fixture", quote.id(), quote.id(), cart, quote, false).orderId();
        assertEquals(1, snapshots.findByOrderId(orderId).size());
        transactions.executeWithoutResult(status -> em.createQuery(
                "delete from OrderLineSnapshot s where s.orderId = :id")
                .setParameter("id", orderId).executeUpdate());
        assertTrue(snapshots.findByOrderId(orderId).isEmpty());
        mvc.perform(get("/orders/" + orderId).with(user(otherStaff).roles("STAFF")))
                .andExpect(status().isForbidden());
        for (String actor : List.of(staff, manager)) {
            mvc.perform(get("/orders/" + orderId).with(user(actor).roles(actor.equals(manager) ? "MANAGER" : "STAFF")))
                    .andExpect(redirectedUrl("/orders"))
                    .andExpect(flash().attribute("error", "Lỗi dữ liệu: đơn " + orderId + " thiếu hoặc có snapshot dòng đơn không nhất quán; cần đối soát lịch sử."));
        }
    }
}
