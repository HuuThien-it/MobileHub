package vn.edu.qnu.mobilehub;

import java.util.List;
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
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.inventory.InventoryService;
import vn.edu.qnu.mobilehub.inventory.StockAlerts;
import vn.edu.qnu.mobilehub.sales.Cart;
import vn.edu.qnu.mobilehub.sales.CartService;
import vn.edu.qnu.mobilehub.sales.CheckoutService;
import vn.edu.qnu.mobilehub.shared.BusinessException;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StockAlertsIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserAccountManagement users;
    @Autowired ProductService products;
    @Autowired InventoryService inventory;
    @Autowired CartService carts;
    @Autowired CheckoutService checkout;
    String manager, staff;

    static String id() { return UUID.randomUUID().toString(); }

    @BeforeEach void setup() {
        manager="ex03-manager-"+id();
        staff="ex03-staff-"+id();
        users.create(manager,UnencryptedPassword.of("EX03-fixture-only!"),Accounts.MANAGER);
        users.create(staff,UnencryptedPassword.of("EX03-fixture-only!"),Accounts.STAFF);
    }

    String product(long quantity) {
        String p=products.create(manager,"EX03-"+id(),"Thiết bị EX03 "+quantity,100000,"Fixture",12);
        if (quantity>0) inventory.replenish(manager,id(),p,quantity);
        return p;
    }

    StockAlerts.Overview managerView(String filter) throws Exception {
        var response=mvc.perform(get("/inventory").param("alert",filter).with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk()).andExpect(view().name("inventory"))
                .andExpect(content().string(containsString("Cảnh báo tồn kho")))
                .andReturn();
        return (StockAlerts.Overview)response.getModelAndView().getModel().get("alerts");
    }

    @Test void managerFiltersUseCurrentRowsAndPreserveFullReplenishmentModel() throws Exception {
        String zero=product(0), low=product(1), boundary=product(5), enough=product(6), inactive=product(2);
        products.discontinue(manager,inactive);
        var all=managerView("all");
        assertTrue(all.outIds().contains(zero));
        assertTrue(all.lowIds().containsAll(List.of(low,boundary)));
        assertFalse(all.lowIds().contains(inactive));
        assertFalse(all.lowIds().contains(enough));
        var lowView=managerView("low");
        assertTrue(lowView.rows().stream().anyMatch(p->p.id().equals(low)));
        assertTrue(lowView.rows().stream().allMatch(p->p.active() && p.stock()>0 && p.stock()<=5));
        assertTrue(managerView("out").rows().stream().allMatch(p->p.active() && p.stock()==0));
        assertTrue(managerView("attention").rows().stream().allMatch(p->p.active() && p.stock()>=0 && p.stock()<=5));
        assertEquals(all.lowIds(),lowView.lowIds());
        assertEquals(all.outIds(),lowView.outIds());
        assertEquals(StockAlerts.Filter.ALL,managerView("unknown").filter());
        var response=mvc.perform(get("/inventory").param("alert","low").with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("inv-stock-alert inv-alert-low")))
                .andReturn();
        @SuppressWarnings("unchecked")
        var full=(List<ProductService.Row>)response.getModelAndView().getModel().get("products");
        assertTrue(full.stream().anyMatch(p->p.id().equals(enough)));
        assertTrue(full.stream().anyMatch(p->p.id().equals(inactive)));
        products.reactivate(manager,inactive);
        assertTrue(managerView("low").lowIds().contains(inactive));
    }

    @Test void staffCannotActivateManagerAlertFilterAndAnonymousRedirects() throws Exception {
        String low=product(1), enough=product(6), inactive=product(1);
        products.discontinue(manager,inactive);
        mvc.perform(get("/inventory").param("alert","attention"))
                .andExpect(status().is3xxRedirection());
        var response=mvc.perform(get("/inventory").param("alert","low").with(user(staff).roles("STAFF")))
                .andExpect(status().isOk()).andExpect(model().attributeDoesNotExist("alerts","receipts"))
                .andExpect(content().string(not(containsString("Cảnh báo tồn kho"))))
                .andExpect(content().string(not(containsString("inv-stock-alert"))))
                .andReturn();
        @SuppressWarnings("unchecked")
        var rows=(List<ProductService.Row>)response.getModelAndView().getModel().get("stockRows");
        assertTrue(rows.stream().anyMatch(p->p.id().equals(low)));
        assertTrue(rows.stream().anyMatch(p->p.id().equals(enough)));
        assertFalse(rows.stream().anyMatch(p->p.id().equals(inactive)));
    }

    @Test void replenishmentAndSaleRefreshAlertsWithoutReplayingStockChanges() throws Exception {
        String p=product(0);
        assertTrue(managerView("out").outIds().contains(p));
        String receipt=id();
        assertEquals(5,inventory.replenish(manager,receipt,p,5));
        assertTrue(managerView("low").lowIds().contains(p));
        inventory.replenish(manager,receipt,p,5);
        assertTrue(managerView("low").lowIds().contains(p));
        inventory.replenish(manager,id(),p,1);
        assertFalse(managerView("attention").lowIds().contains(p));
        Cart c=new Cart();
        carts.change(staff,c,p,1,true);
        var quote=carts.quote(staff,"ex03-session",c);
        assertThrows(BusinessException.class,()->checkout.confirm(staff,"ex03-session",quote.id(),quote.id(),c,quote,true));
        assertFalse(managerView("attention").lowIds().contains(p));
        checkout.confirm(staff,"ex03-session",quote.id(),quote.id(),c,quote,false);
        assertTrue(managerView("low").lowIds().contains(p));
        checkout.confirm(staff,"ex03-session",quote.id(),quote.id(),c,quote,false);
        assertEquals(5,products.search("",true).stream().filter(r->r.id().equals(p)).findFirst().orElseThrow().stock());
        Cart last=new Cart();
        carts.change(staff,last,p,5,true);
        var lastQuote=carts.quote(staff,"ex03-session",last);
        checkout.confirm(staff,"ex03-session",lastQuote.id(),lastQuote.id(),last,lastQuote,false);
        assertTrue(managerView("out").outIds().contains(p));
        assertFalse(managerView("low").lowIds().contains(p));
    }
}
