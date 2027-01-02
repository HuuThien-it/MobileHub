package vn.edu.qnu.mobilehub;

import java.util.UUID;
import org.junit.jupiter.api.*;
import org.salespointframework.useraccount.*;
import org.salespointframework.useraccount.Password.UnencryptedPassword;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.qnu.mobilehub.account.*;
import vn.edu.qnu.mobilehub.shared.BusinessException;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.inventory.InventoryService;
import vn.edu.qnu.mobilehub.sales.*;
import vn.edu.qnu.mobilehub.order.HistoryService;

import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountManagementTest {

    @Autowired UserAccountManagement users;
    @Autowired AccountManagementService service;
    @Autowired MockMvc mvc;
    @Autowired ProductService products;
    @Autowired InventoryService inventory;
    @Autowired CartService carts;
    @Autowired CheckoutService checkout;
    @Autowired HistoryService history;

    private static final String PASSWORD = "Account-test-only-2027!";
    private static final String NEW_PASSWORD = "Changed-test-only-2027!";

    String manager, staff;

    String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    @BeforeEach
    void setup() {
        manager = unique("manager");
        staff = unique("staff");

        users.create(manager, UnencryptedPassword.of(PASSWORD),
            Accounts.MANAGER);

        users.create(staff, UnencryptedPassword.of(PASSWORD),
            Accounts.STAFF);
    }

    MockHttpSession login(String username, String password)
            throws Exception {

        var result = mvc.perform(formLogin("/login")
                .user(username).password(password))
            .andExpect(authenticated().withUsername(username))
            .andReturn();

        return (MockHttpSession)
            result.getRequest().getSession(false);
    }

    @Test
    void managerCanRenderAccountPage() throws Exception {
        mvc.perform(get("/manage/accounts")
                .session(login(manager, PASSWORD)))
            .andExpect(status().isOk())
            .andExpect(view().name("accounts"))
            .andExpect(content().string(containsString(staff)))
            .andExpect(content().string(
                not(containsString(PASSWORD))));
    }

    @Test
    void staffCannotAccessManagement() throws Exception {
        var session = login(staff, PASSWORD);

        mvc.perform(get("/manage/accounts").session(session))
            .andExpect(status().isForbidden());

        for (String path : new String[]{
                "", "/update", "/password", "/status"}) {

            mvc.perform(post("/manage/accounts" + path)
                    .session(session).with(csrf())
                    .param("username", staff)
                    .param("password", NEW_PASSWORD)
                    .param("enabled", "false"))
                .andExpect(status().isForbidden());
        }

        assertThrows(AccessDeniedException.class,
            () -> service.search(staff, ""));
    }

    @Test
    void createEmployeeThroughHttp() throws Exception {
        String username = unique("employee");

        mvc.perform(post("/manage/accounts")
                .session(login(manager, PASSWORD))
                .with(csrf())
                .param("username", username)
                .param("password", PASSWORD)
                .param("firstname", "An")
                .param("lastname", "Nguyen")
                .param("email", "an@example.com"))
            .andExpect(redirectedUrl("/manage/accounts"))
            .andExpect(flash().attributeExists("success"));

        var user = users.findByUsername(username).orElseThrow();

        assertTrue(user.hasRole(Accounts.STAFF));
        assertFalse(user.hasRole(Accounts.MANAGER));
        assertTrue(user.isEnabled());
        assertEquals("An", user.getFirstname());
        assertEquals("an@example.com", user.getEmail());

        login(username, PASSWORD);
    }

    @Test
    void duplicateUsernameRejected() {
        assertThrows(BusinessException.class,
            () -> service.create(manager,
                staff.toUpperCase(java.util.Locale.ROOT),
                PASSWORD, "", "", ""));
    }

    @Test
    void invalidInputsRejected() {
        assertThrows(BusinessException.class,
            () -> service.create(manager, "a",
                PASSWORD, "", "", ""));

        assertThrows(BusinessException.class,
            () -> service.create(manager, unique("invalid"),
                "short", "", "", ""));

        assertThrows(BusinessException.class,
            () -> service.create(manager, unique("invalid"),
                PASSWORD, "", "", "invalid-email"));

        assertThrows(BusinessException.class,
            () -> service.resetPassword(manager, staff,
                "a".repeat(73)));
    }

    @Test
    void updateAndSearchPreserveIdentity() {
        var before = users.findByUsername(staff)
            .orElseThrow().getId();

        service.update(manager, staff,
            "Van An", "Nguyen", "employee@example.com");

        var after = users.findByUsername(staff).orElseThrow();

        assertEquals(before, after.getId());
        assertEquals("Van An", after.getFirstname());
        assertEquals("Nguyen", after.getLastname());
        assertEquals("employee@example.com", after.getEmail());

        assertTrue(service.search(manager, "VAN AN")
            .stream().anyMatch(a -> a.username().equals(staff)));
    }

    @Test
    void passwordResetChangesLoginCredentials() throws Exception {
        service.resetPassword(manager, staff, NEW_PASSWORD);

        mvc.perform(formLogin("/login")
                .user(staff).password(PASSWORD))
            .andExpect(unauthenticated());

        login(staff, NEW_PASSWORD);
    }

    @Test
    void disabledAccountCannotLoginUntilEnabled()
            throws Exception {

        service.setEnabled(manager, staff, false);

        assertFalse(users.findByUsername(staff)
            .orElseThrow().isEnabled());

        mvc.perform(formLogin("/login")
                .user(staff).password(PASSWORD))
            .andExpect(unauthenticated());

        service.setEnabled(manager, staff, true);

        login(staff, PASSWORD);
    }

    @Test
    void disabledExistingSessionCannotAccessBusiness()
            throws Exception {

        var session = login(staff, PASSWORD);

        service.setEnabled(manager, staff, false);

        mvc.perform(get("/products").session(session))
            .andExpect(redirectedUrl("/login?expired"));

        assertTrue(session.isInvalid());
    }

    @Test
    void unlockingDoesNotRestoreOldSession()
            throws Exception {

        var session = login(staff, PASSWORD);

        service.setEnabled(manager, staff, false);
        service.setEnabled(manager, staff, true);

        mvc.perform(get("/products").session(session))
            .andExpect(redirectedUrl("/login?expired"));

        assertTrue(session.isInvalid());

        mvc.perform(get("/products")
                .session(login(staff, PASSWORD)))
            .andExpect(status().isOk());
    }

    @Test
    void passwordResetRevokesAllOldSessions()
            throws Exception {

        var first = login(staff, PASSWORD);
        var second = login(staff, PASSWORD);

        service.resetPassword(manager, staff, NEW_PASSWORD);

        mvc.perform(get("/products").session(first))
            .andExpect(redirectedUrl("/login?expired"));

        mvc.perform(get("/orders").session(second))
            .andExpect(redirectedUrl("/login?expired"));

        assertTrue(first.isInvalid());
        assertTrue(second.isInvalid());

        login(staff, NEW_PASSWORD);
    }

    @Test
    void concurrentDuplicateCreationOnlyOneSucceeds()
            throws Exception {

        String username = unique("employee");
        var start = new java.util.concurrent.CountDownLatch(1);

        try (var executor = java.util.concurrent.Executors
                .newVirtualThreadPerTaskExecutor()) {

            java.util.concurrent.Callable<Boolean> attempt = () -> {
                start.await();

                try {
                    service.create(manager, username,
                        PASSWORD, "", "", "");
                    return true;
                } catch (BusinessException e) {
                    return false;
                }
            };

            var first = executor.submit(attempt);
            var second = executor.submit(attempt);

            start.countDown();

            int successes =
                (first.get(15, java.util.concurrent.TimeUnit.SECONDS) ? 1 : 0)
                + (second.get(15, java.util.concurrent.TimeUnit.SECONDS) ? 1 : 0);

            assertEquals(1, successes);
        }

        assertEquals(1L, users.findAll().stream()
            .filter(u -> username.equalsIgnoreCase(u.getUsername()))
            .count());
    }

    @Test
    void managerAccountsAreProtected() {
        assertThrows(BusinessException.class,
            () -> service.setEnabled(manager, manager, false));

        assertThrows(BusinessException.class,
            () -> service.resetPassword(manager,
                manager, NEW_PASSWORD));

        assertThrows(BusinessException.class,
            () -> service.update(manager,
                manager, "Changed", "", ""));

        assertTrue(users.findByUsername(manager)
            .orElseThrow().isEnabled());
    }

    @Test
    void csrfRequiredForMutation() throws Exception {
        mvc.perform(post("/manage/accounts/status")
                .session(login(manager, PASSWORD))
                .param("username", staff)
                .param("enabled", "false"))
            .andExpect(status().isForbidden());

        assertTrue(users.findByUsername(staff)
            .orElseThrow().isEnabled());
    }

    @Test
    void disablingEmployeePreservesSalesHistory() {
        String product = products.create(manager,
            unique("SKU"), "Test phone", 100000,
            "MobileHub", 12);

        inventory.replenish(manager, UUID.randomUUID().toString(),
            product, 5);

        var cart = new Cart();
        carts.change(staff, cart, product, 2, true);

        String session = unique("session");
        var quote = carts.quote(staff, session, cart);

        String order = checkout.confirm(staff, session,
            quote.id(), quote.id(), cart, quote, false)
            .orderId();

        assertEquals(200000, history.detail(manager, order).total());

        service.setEnabled(manager, staff, false);

        assertEquals(200000, history.detail(manager, order).total());

        service.setEnabled(manager, staff, true);

        assertEquals(200000, history.detail(staff, order).total());
    }
}