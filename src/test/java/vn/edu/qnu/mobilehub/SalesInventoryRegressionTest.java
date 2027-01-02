package vn.edu.qnu.mobilehub;

import java.util.List;
import java.util.UUID;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.salespointframework.useraccount.UserAccountManagement;
import org.salespointframework.useraccount.Password.UnencryptedPassword;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.inventory.InventoryService;
import vn.edu.qnu.mobilehub.order.HistoryService;
import vn.edu.qnu.mobilehub.sales.*;
import vn.edu.qnu.mobilehub.shared.BusinessException;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SalesInventoryRegressionTest {
    @Autowired UserAccountManagement users;
    @Autowired ProductService products;
    @Autowired InventoryService inventory;
    @Autowired CartService carts;
    @Autowired CheckoutService checkout;
    @Autowired HistoryService history;
    @Autowired TransactionTemplate tx;
    @Autowired EntityManager em;
    @Autowired MockMvc mvc;
    String manager, staff;

    static String id() { return UUID.randomUUID().toString(); }

    @BeforeEach void accounts() {
        manager = "manager-" + id(); staff = "staff-" + id();
        users.create(manager, UnencryptedPassword.of("Regression-test-only!"), Accounts.MANAGER);
        users.create(staff, UnencryptedPassword.of("Regression-test-only!"), Accounts.STAFF);
    }

    String product(long stock) {
        String p = products.create(manager, "SKU-" + id(), "Điện thoại thử", 100000, "MobileHub", 12);
        if (stock > 0) inventory.replenish(manager, id(), p, stock);
        return p;
    }

    long stock(String p) {
        return products.search("", true).stream().filter(x -> x.id().equals(p)).findFirst().orElseThrow().stock();
    }

    @Test void cumulativeQuantityLimitPreservesCart() {
        String p = product(Cart.MAX_QUANTITY_PER_PRODUCT);
        inventory.replenish(manager, id(), p, 1);
        Cart c = new Cart();
        carts.change(staff,c, p, Cart.MAX_QUANTITY_PER_PRODUCT, true);
        assertThrows(BusinessException.class, () -> carts.change(staff,c, p, 1, true));
        assertEquals(Cart.MAX_QUANTITY_PER_PRODUCT, c.items().get(p));
        assertEquals(100000L * Cart.MAX_QUANTITY_PER_PRODUCT, carts.quote(staff,"test-session",c).total());
        assertThrows(BusinessException.class, () -> c.put(p, Cart.MAX_QUANTITY_PER_PRODUCT + 1));
        assertEquals(Cart.MAX_QUANTITY_PER_PRODUCT + 1L, stock(p));
    }

    @Test void successfulTokenRejectsDifferentPayloadAndReplaysIdentically() {
        String p = product(5);
        Cart c = new Cart(); carts.change(staff,c, p, 2, true);
        var q = carts.quote(staff,"test-session",c);
        String order = checkout.confirm(staff,"test-session",q.id(),q.id(),c,q,false).orderId();
        assertEquals(order, checkout.confirm(staff,"test-session",q.id(),q.id(),c,q,false).orderId());
        assertEquals(order, checkout.confirm(staff,"test-session",q.id(),q.id(),null,null,false).orderId());
        assertThrows(BusinessException.class, () -> checkout.confirm(staff,"test-session",q.id(),q.id(),c,q,true));
        assertThrows(BusinessException.class, () -> checkout.confirm(staff,"test-session",q.id(),q.id(),null,null,true));
        var l = q.lines().getFirst();
        var changed = new CartService.Quote(q.id(),q.actorId(),q.sessionId(),q.cartId(),q.revision(), List.of(new CartService.Line(l.id(),l.sku(), l.name(), 1, l.unitPrice(), l.unitPrice())), l.unitPrice());
        assertThrows(BusinessException.class, () -> checkout.confirm(staff,"test-session",q.id(),q.id(),c,changed,false));
        assertEquals(3, stock(p));
        assertEquals(1, history.list(staff).size());
    }

    @Test void receiptRollbackAndRetryAreAtomic() {
        String p = product(0); String request = id();
        int before = inventory.receipts(manager).size();
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(s -> {
            inventory.replenish(manager, request, p, 3);
            em.flush();
            throw new IllegalStateException("Rollback sau khi ghi phiếu");
        }));
        assertEquals(0, stock(p));
        assertEquals(before, inventory.receipts(manager).size());
        assertEquals(3, inventory.replenish(manager, request, p, 3));
        assertEquals(3, inventory.replenish(manager, request, p, 3));
        assertThrows(BusinessException.class, () -> inventory.replenish(manager, request, p, 4));
        assertEquals(before + 1, inventory.receipts(manager).size());
        assertEquals(3, stock(p));
    }

    @Test void invalidQuantitiesRedirectAndPreserveInventoryAndCart() throws Exception {
        String p = product(5); var session = new MockHttpSession();
        int before = inventory.receipts(manager).size();
        mvc.perform(post("/cart/change").with(user(staff).roles("STAFF")).with(csrf()).session(session)
                .param("id", p).param("quantity", "2")).andExpect(redirectedUrl("/cart"));
        for (String bad : List.of("1.5", "", "-1", "1000001", "999999999999999999999")) {
            mvc.perform(post("/manage/inventory/replenish").with(user(manager).roles("MANAGER")).with(csrf())
                    .param("id", p).param("requestId", id()).param("quantity", bad))
                    .andExpect(redirectedUrl("/inventory")).andExpect(flash().attributeExists("error"));
            mvc.perform(post("/cart/change").with(user(staff).roles("STAFF")).with(csrf()).session(session)
                    .param("id", p).param("quantity", bad))
                    .andExpect(redirectedUrl("/cart")).andExpect(flash().attributeExists("error"));
        }
        assertEquals(2, ((Cart) session.getAttribute("cart")).items().get(p));
        assertEquals(before, inventory.receipts(manager).size());
        assertEquals(5, stock(p));
    }

    @Test void oldCheckoutReplayDoesNotClearNewCart() throws Exception {
        String p = product(5); var session = new MockHttpSession();
        mvc.perform(post("/cart/change").with(user(staff).roles("STAFF")).with(csrf()).session(session)
                .param("id", p).param("quantity", "1")).andExpect(redirectedUrl("/cart"));
        mvc.perform(get("/cart").with(user(staff).roles("STAFF")).session(session)).andExpect(status().isOk());
        var old = (CartService.Quote) session.getAttribute("quote");
        var response = mvc.perform(post("/cart/checkout").with(user(staff).roles("STAFF")).with(csrf()).session(session)
                .param("requestId", old.id())).andExpect(status().is3xxRedirection()).andReturn().getResponse();
        String url = response.getRedirectedUrl(); assertTrue(url.startsWith("/orders/"));
        mvc.perform(post("/cart/change").with(user(staff).roles("STAFF")).with(csrf()).session(session)
                .param("id", p).param("quantity", "2")).andExpect(redirectedUrl("/cart"));
        mvc.perform(get("/cart").with(user(staff).roles("STAFF")).session(session)).andExpect(status().isOk());
        var next = (CartService.Quote) session.getAttribute("quote");
        mvc.perform(post("/cart/checkout").with(user(staff).roles("STAFF")).with(csrf()).session(session)
                .param("requestId", old.id())).andExpect(redirectedUrl(url));
        assertEquals(next.id(), ((CartService.Quote) session.getAttribute("quote")).id());
        assertEquals(2, ((Cart) session.getAttribute("cart")).items().get(p));
        assertEquals(4, stock(p));
    }

    @Test void receiptCodeVisibleOnlyToManager() throws Exception {
        String p = product(0); String request = id();
        mvc.perform(post("/manage/inventory/replenish").with(user(manager).roles("MANAGER")).with(csrf())
                .param("id", p).param("requestId", request).param("quantity", "2"))
                .andExpect(redirectedUrl("/inventory")).andExpect(flash().attribute("success", containsString(request)));
        mvc.perform(get("/inventory").with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk()).andExpect(content().string(containsString(request)));
        mvc.perform(get("/inventory").with(user(staff).roles("STAFF")))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.not(containsString(request))));
        mvc.perform(post("/manage/inventory/replenish").with(user(staff).roles("STAFF")).with(csrf())
                .param("id", p).param("requestId", id()).param("quantity", "2")).andExpect(status().isForbidden());
        assertEquals(2, stock(p));
    }

    static List<String> malformedRequestIds() {
        return List.of("", "-".repeat(36), "a".repeat(36),
                "12345678-1234-1234-1234-123456789abz",
                "1234567-1234-1234-1234-123456789abcd",
                "12345678-1234-1234-1234-123456789ABC");
    }

    @Test void receiptRequiresCanonicalUuidAndRejectedRequestsDoNotChangeStock() throws Exception {
        String p = product(5);
        int before = inventory.receipts(manager).size();
        assertThrows(BusinessException.class, () -> inventory.replenish(manager, null, p, 1));
        for (String invalid : malformedRequestIds()) {
            var error = assertThrows(BusinessException.class, () -> inventory.replenish(manager, invalid, p, 1));
            assertEquals("Mã yêu cầu nhập không hợp lệ.", error.getMessage());
            mvc.perform(post("/manage/inventory/replenish").with(user(manager).roles("MANAGER")).with(csrf())
                    .param("id", p).param("requestId", invalid).param("quantity", "1"))
                    .andExpect(redirectedUrl("/inventory"))
                    .andExpect(flash().attribute("error", "Mã yêu cầu nhập không hợp lệ."));
        }
        assertEquals(5, stock(p));
        assertEquals(before, inventory.receipts(manager).size());
        String valid = id();
        assertEquals(6, inventory.replenish(manager, valid, p, 1));
        assertEquals(6, inventory.replenish(manager, valid, p, 1));
        assertEquals(before + 1, inventory.receipts(manager).size());
    }

    @Test void checkoutRequiresCanonicalUuidAndRejectedRequestsPreserveCart() throws Exception {
        String p = product(5); var session = new MockHttpSession();
        mvc.perform(post("/cart/change").with(user(staff).roles("STAFF")).with(csrf()).session(session)
                .param("id", p).param("quantity", "2")).andExpect(redirectedUrl("/cart"));
        mvc.perform(get("/cart").with(user(staff).roles("STAFF")).session(session)).andExpect(status().isOk());
        var valid = (CartService.Quote) session.getAttribute("quote");
        assertThrows(BusinessException.class, () -> checkout.confirm(staff,session.getId(),null,valid.id(),(Cart)session.getAttribute("cart"),valid,false));
        for (String invalid : malformedRequestIds()) {
            // A structurally valid quote with a malformed ID must also be rejected by the service.
            var fabricated = new CartService.Quote(invalid,valid.actorId(),valid.sessionId(),valid.cartId(),valid.revision(),valid.lines(),valid.total());
            var error = assertThrows(BusinessException.class, () -> checkout.confirm(staff,session.getId(),invalid,invalid,(Cart)session.getAttribute("cart"),fabricated,false));
            assertEquals("Mã xác nhận không hợp lệ.", error.getMessage());
            mvc.perform(post("/cart/checkout").with(user(staff).roles("STAFF")).with(csrf()).session(session)
                    .param("requestId", invalid))
                    .andExpect(redirectedUrl("/cart"))
                    .andExpect(flash().attribute("error", "Mã xác nhận không hợp lệ."));
        }
        assertEquals(5, stock(p));
        assertTrue(history.list(staff).isEmpty());
        assertEquals(2, ((Cart) session.getAttribute("cart")).items().get(p));
        assertEquals(valid.id(), ((CartService.Quote) session.getAttribute("quote")).id());
        var response = mvc.perform(post("/cart/checkout").with(user(staff).roles("STAFF")).with(csrf()).session(session)
                .param("requestId", valid.id())).andExpect(status().is3xxRedirection()).andReturn().getResponse();
        assertTrue(response.getRedirectedUrl().startsWith("/orders/"));
        assertEquals(3, stock(p));
        assertEquals(1, history.list(staff).size());
    }
    @Test void fr07InvalidCatalogEditsPruneImmediatelyBeforeRedirect() throws Exception {
        for (String bad : List.of("0","-1","1.5","","1000001","999999999999999999999")) {
            String inactive = product(5), active = product(7);
            var session = new MockHttpSession();
            Cart c = new Cart();
            carts.change(staff,c,inactive,1,true);
            carts.change(staff,c,active,2,true);
            session.setAttribute("cart",c);
            var old = carts.quote(staff,session.getId(),c);
            session.setAttribute("quote",old);
            products.discontinue(manager,inactive);
            mvc.perform(post("/cart/change").session(session).with(user(staff).roles("STAFF")).with(csrf())
                    .param("id",active).param("quantity",bad).param("add","true").param("fromProducts","true"))
                    .andExpect(redirectedUrl("/products"))
                    .andExpect(flash().attribute("error",containsString("Đã loại sản phẩm ngừng kinh doanh")));
            assertEquals(java.util.Map.of(active,2),c.items()); // no GET /cart yet
            assertNull(session.getAttribute("quote"));
            assertFalse(old.matchesCart(c.state()));
            assertThrows(BusinessException.class,() -> checkout.confirm(staff,session.getId(),id(),old.id(),c,old,false));
            assertEquals(5,stock(inactive)); assertEquals(7,stock(active));
            assertTrue(history.list(staff).isEmpty());
            mvc.perform(get("/cart").session(session).with(user(staff).roles("STAFF")))
                    .andExpect(status().isOk());
            var fresh=(CartService.Quote)session.getAttribute("quote");
            assertNotEquals(old.id(),fresh.id());
            assertEquals(200000L,fresh.total());
        }
    }

    @Test void fr07DirectServicePrunesAllInactiveBeforeValidOrInvalidMutation() {
        String a=product(3), b=product(4), keep=product(5);
        Cart c=new Cart();
        carts.change(staff,c,a,1,true);carts.change(staff,c,b,1,true);carts.change(staff,c,keep,1,true);
        var old=carts.quote(staff,"session",c);
        products.discontinue(manager,a);products.discontinue(manager,b);
        assertTrue(assertThrows(BusinessException.class,()->carts.change(staff,c,keep,2,false))
                .getMessage().contains("Đã loại"));
        assertEquals(java.util.Map.of(keep,1),c.items());
        assertFalse(old.matchesCart(c.state()));
        carts.change(staff,c,keep,2,false);
        assertEquals(2,c.items().get(keep));
        products.reactivate(manager,a);
        carts.change(staff,c,a,1,true);
        products.discontinue(manager,a);
        assertThrows(BusinessException.class,()->carts.change(staff,c,keep,0,false));
        assertEquals(java.util.Map.of(keep,2),c.items());
        assertEquals(3,stock(a)); assertEquals(4,stock(b)); assertEquals(5,stock(keep));
    }

    @Test void fr07RemovePrunesAndWarnsWithoutSilentlyApplyingSecondEdit() throws Exception {
        String a=product(3), b=product(3);var session=new MockHttpSession();
        Cart c=new Cart();session.setAttribute("cart",c);
        carts.change(staff,c,a,1,true);carts.change(staff,c,b,1,true);
        var old=carts.quote(staff,session.getId(),c);session.setAttribute("quote",old);
        products.discontinue(manager,a);
        mvc.perform(post("/cart/remove").session(session).with(user(staff).roles("STAFF")).with(csrf()).param("id",b))
                .andExpect(redirectedUrl("/cart")).andExpect(flash().attribute("error",containsString("Đã loại")));
        assertEquals(java.util.Map.of(b,1),c.items());assertNull(session.getAttribute("quote"));
        mvc.perform(post("/cart/remove").session(session).with(user(staff).roles("STAFF")).with(csrf()).param("id",b))
                .andExpect(redirectedUrl("/cart"));
        assertTrue(c.items().isEmpty());assertNull(carts.quote(staff,session.getId(),c));
        assertEquals(3,stock(a));assertEquals(3,stock(b));
    }

    @Test void fr07UnauthorizedRequestDoesNotPruneStaffCart() throws Exception {
        String a=product(3);var session=new MockHttpSession();Cart c=new Cart();session.setAttribute("cart",c);
        carts.change(staff,c,a,1,true);
        var old=carts.quote(staff,session.getId(),c);session.setAttribute("quote",old);
        products.discontinue(manager,a);
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->carts.change(manager,c,a,0,false));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->carts.remove(manager,c,a));
        mvc.perform(post("/cart/change").session(session).with(user(manager).roles("MANAGER")).with(csrf())
                .param("id",a).param("quantity","0")).andExpect(status().isForbidden());
        assertTrue(old.matchesCart(c.state()));assertSame(old,session.getAttribute("quote"));
    }

    @Test void fr07CachedCompletedQuoteCannotHideInactiveItems() throws Exception {
        String a=product(3);var session=new MockHttpSession();Cart c=new Cart();session.setAttribute("cart",c);
        carts.change(staff,c,a,1,true);
        var old=carts.quote(staff,session.getId(),c);
        session.setAttribute("quote",old);session.setAttribute("completedQuote",old);
        products.discontinue(manager,a);
        mvc.perform(get("/cart").session(session).with(user(staff).roles("STAFF")))
                .andExpect(status().isOk()).andExpect(model().attribute("error",containsString("Đã loại")));
        assertTrue(c.items().isEmpty());assertNull(session.getAttribute("quote"));assertNull(session.getAttribute("completedQuote"));
        assertFalse(old.matchesCart(c.state()));assertEquals(3,stock(a));
    }

    @Test void fr07PruneDoesNotDiscardPendingCommittedRecoveryCommand() throws Exception {
        String a=product(3);var session=new MockHttpSession();Cart c=new Cart();session.setAttribute("cart",c);
        carts.change(staff,c,a,1,true);
        var old=carts.quote(staff,session.getId(),c);
        session.setAttribute("quote",old);String key=id();
        // Force a completed order with the session still holding its original command.
        var order=checkout.confirm(staff,session.getId(),key,old.id(),c,old,false).orderId();
        // Pending is a package-local controller record; use the actual type, not a fake quote.
        var ctor=Class.forName("vn.edu.qnu.mobilehub.sales.SalesController$Pending")
                .getDeclaredConstructor(String.class,String.class,CartService.Quote.class,boolean.class);
        ctor.setAccessible(true);Object pending=ctor.newInstance(key,old.id(),old,false);
        session.setAttribute("pendingCheckout",pending);
        products.discontinue(manager,a);
        mvc.perform(get("/cart").session(session).with(user(staff).roles("STAFF")))
                .andExpect(status().isOk()).andExpect(model().attribute("error",containsString("Đã loại")));
        assertTrue(c.items().isEmpty());assertNull(session.getAttribute("quote"));
        assertSame(pending,session.getAttribute("pendingCheckout"));
        mvc.perform(post("/cart/checkout").session(session).with(user(staff).roles("STAFF")).with(csrf())
                .param("requestId",key).param("quoteId",old.id())).andExpect(redirectedUrl("/orders/"+order));
        assertNull(session.getAttribute("pendingCheckout"));assertEquals(2,stock(a));
        assertEquals(1,history.list(staff).size());
    }

}
