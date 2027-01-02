package vn.edu.qnu.mobilehub;

import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.salespointframework.useraccount.*;
import org.salespointframework.useraccount.Password.UnencryptedPassword;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.inventory.InventoryService;
import vn.edu.qnu.mobilehub.sales.*;
import vn.edu.qnu.mobilehub.order.HistoryService;
import vn.edu.qnu.mobilehub.shared.BusinessException;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MobileHubScenarioTest {
    @Autowired UserAccountManagement users;
    @Autowired ProductService products;
    @Autowired InventoryService inventory;
    @Autowired CartService carts;
    @Autowired CheckoutService checkout;
    @Autowired HistoryService history;
    @Autowired TransactionTemplate tx;
    @Autowired MockMvc mvc;
    String manager,staff,other;
    private static final String PASSWORD="Test-case-only-2026!";
    private String id(){return UUID.randomUUID().toString();}
    @BeforeEach void accounts(){
        manager="manager-"+id();staff="staff-"+id();other="other-"+id();
        users.create(manager, UnencryptedPassword.of(PASSWORD), Accounts.MANAGER);
        users.create(staff, UnencryptedPassword.of(PASSWORD), Accounts.STAFF);
        users.create(other, UnencryptedPassword.of(PASSWORD), Accounts.STAFF);
    }
    String product(long price,long stock){
        String sku="SKU-"+id();
        String product=products.create(manager,sku,"Điện thoại mẫu",price,"MobileHub",12);
        if(stock>0) inventory.replenish(manager,id(),product,stock);
        return product;
    }
    long stock(String id){return products.search("",true).stream().filter(p->p.id().equals(id)).findFirst().orElseThrow().stock();}
    final java.util.Map<String,Cart> quoteCarts=new java.util.HashMap<>();
    CartService.Quote boundQuote(String actor,Cart cart){
        var q=carts.quote(actor,"test-session-"+actor,cart);quoteCarts.put(q.id(),cart);return q;
    }
    CartService.Quote quote(String product,int qty){return quoteFor(staff,product,qty);}
    CartService.Quote quoteFor(String actor,String product,int qty){
        var cart=new Cart();carts.change(actor,cart,product,qty,true);return boundQuote(actor,cart);
    }
    String confirm(String actor,String requestId,CartService.Quote quote,boolean fail){
        return checkout.confirm(actor,"test-session-"+actor,requestId,quote==null?requestId:quote.id(),
                quote==null?null:quoteCarts.get(quote.id()),quote,fail).orderId();
    }

    @Test void vndFullFlowAndHistoricalPrice(){
        String a=product(100000,5),b=product(50000,4);
        var cart=new Cart();carts.change(staff,cart,a,1,true);carts.change(staff,cart,a,1,true);carts.change(staff,cart,b,1,true);
        var quote=boundQuote(staff,cart); assertEquals(250000,quote.total());
        String order=confirm(staff,quote.id(),quote,false);
        assertEquals(3,stock(a));assertEquals(3,stock(b));assertEquals(250000,history.detail(staff,order).total());
        products.update(manager,a,"Tên mới",120000,"MobileHub",12);
        products.discontinue(manager,a);
        assertFalse(products.require(a).isActive());
        var row=history.detail(staff,order);
        assertEquals(250000,row.total());assertTrue(row.lines().stream().anyMatch(l->l.productId().equals(a)&&l.unitPrice()==100000&&l.name().equals("Điện thoại mẫu")));
        assertEquals(1,history.list(staff).size());
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->history.detail(other,order));
        assertTrue(history.list(manager).stream().anyMatch(o->o.id().equals(order)));
        assertTrue(history.list(other).isEmpty());
        assertEquals(order,confirm(staff,quote.id(),null,false));assertEquals(3,stock(a));
    }

    @Test void invalidQuantityAndReceiptReplay(){
        String a=product(100000,5);
        int before=inventory.receipts(manager).size();
        String request=id();
        assertEquals(8,inventory.replenish(manager,request,a,3));
        assertEquals(8,inventory.replenish(manager,request,a,3));
        assertEquals(before+1,inventory.receipts(manager).size());
        assertThrows(BusinessException.class,()->inventory.replenish(manager,id(),a,0));
        assertThrows(BusinessException.class,()->inventory.replenish(manager,id(),a,-1));
        var cart=new Cart();carts.change(staff,cart,a,1,true);
        assertThrows(BusinessException.class,()->carts.change(staff,cart,a,0,false));
        assertThrows(BusinessException.class,()->carts.change(staff,cart,a,9,false));
        assertEquals(1,cart.items().get(a));assertEquals(8,stock(a));
        cart.remove(a);assertTrue(cart.items().isEmpty());
        assertNull(carts.quote(staff,"test-session-"+staff,cart));
        String emptyRequest=id();
        assertThrows(BusinessException.class,()->checkout.confirm(staff,"test-session-"+staff,emptyRequest,emptyRequest,cart,null,false));
        assertEquals(8,stock(a));assertTrue(history.list(staff).isEmpty());
    }

    @Test void failedPaymentAndStaleStockNeverChangeOrderOrInventory(){
        String a=product(100000,1);
        var q=quote(a,1);
        assertThrows(BusinessException.class,()->confirm(staff,q.id(),q,true));
        assertEquals(1,stock(a));assertTrue(history.list(staff).isEmpty());
        var q2=quoteFor(other,a,1);confirm(other,q2.id(),q2,false);
        assertThrows(BusinessException.class,()->confirm(staff,q.id(),q,false));
        assertEquals(0,stock(a));assertTrue(history.list(staff).isEmpty());
    }

    @Test void priceChangesRequireNewConfirmation(){
        String a=product(100000,2);
        var q=quote(a,1);
        products.update(manager,a,"Tên mới",120000,"MobileHub",12);
        assertThrows(BusinessException.class,()->confirm(staff,q.id(),q,false));
        assertEquals(2,stock(a));assertTrue(history.list(staff).isEmpty());
        var newQuote=quote(a,1);String result=confirm(staff,newQuote.id(),newQuote,false);
        assertEquals(120000,history.detail(staff,result).total());
    }
    @Test void transactionRollbackAfterCompletion(){
        String a=product(100000,5);
        var q=quote(a,2);
        assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(s->{
            confirm(staff,q.id(),q,false);
            throw new IllegalStateException("Mô phỏng lỗi khi kết thúc transaction");
        }));
        assertEquals(5,stock(a));assertTrue(history.list(staff).isEmpty());
        confirm(staff,q.id(),q,false);assertEquals(3,stock(a));
    }
    @Test void concurrentCheckoutOnlyOneSucceeds() throws Exception{
        String a=product(100000,1);var q1=quote(a,1);var q2=quoteFor(other,a,1);
        try(var executor=Executors.newVirtualThreadPerTaskExecutor()){
            var begin=new CountDownLatch(1);
            var f1=executor.submit(()->attempt(begin,staff,q1));
            var f2=executor.submit(()->attempt(begin,other,q2));
            begin.countDown();
            assertEquals(1,(f1.get(15,TimeUnit.SECONDS)?1:0)+(f2.get(15,TimeUnit.SECONDS)?1:0));
        }
        assertEquals(0,stock(a));
    }
    boolean attempt(CountDownLatch begin,String seller,CartService.Quote q) throws Exception{
        begin.await();try{confirm(seller,q.id(),q,false);return true;}catch(BusinessException e){return false;}
    }
    @Test void actualLoginRoleAndLogout() throws Exception {
        var result=mvc.perform(formLogin("/login").user(manager).password(PASSWORD)).andExpect(authenticated().withUsername(manager)).andExpect(redirectedUrl("/products")).andReturn();
        var session=(MockHttpSession)result.getRequest().getSession(false);
        mvc.perform(get("/products").session(session)).andExpect(status().isOk()).andExpect(view().name("products"));
        mvc.perform(get("/inventory").session(session)).andExpect(status().isOk());
        mvc.perform(post("/logout").session(session).with(csrf())).andExpect(redirectedUrl("/"));
        String a=product(100000,5);
        var staffLogin=mvc.perform(formLogin("/login").user(staff).password(PASSWORD)).andExpect(authenticated().withUsername(staff)).andReturn();
        var staffSession=(MockHttpSession)staffLogin.getRequest().getSession(false);
        mvc.perform(post("/manage/inventory/replenish").session(staffSession).with(csrf()).param("id",a).param("quantity","1").param("requestId",id())).andExpect(status().isForbidden());
        mvc.perform(post("/manage/products").session(staffSession).with(csrf()).param("sku","bad")).andExpect(status().isForbidden());
        mvc.perform(get("/products").session(staffSession)).andExpect(status().isOk());
        mvc.perform(post("/cart/change").session(staffSession).with(csrf()).param("id",a).param("quantity","2").param("add","true")).andExpect(redirectedUrl("/cart"));
        mvc.perform(get("/cart").session(staffSession)).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("200.000")));
        var q=(CartService.Quote)staffSession.getAttribute("quote");
        var checkoutResult=mvc.perform(post("/cart/checkout").session(staffSession).with(csrf()).param("requestId",q.id())).andExpect(status().is3xxRedirection()).andReturn();
        String path=checkoutResult.getResponse().getRedirectedUrl();assertTrue(path.startsWith("/orders/"));
        mvc.perform(get(path).session(staffSession)).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("200.000")));
        mvc.perform(get("/orders").session(staffSession)).andExpect(status().isOk());
        assertEquals(3,stock(a));
    }
    @Test void duplicateSkuAndSearch(){
        String sku="SKU-"+id();
        String p=products.create(manager,sku,"Ốp lưng mẫu",50000,"Test",6);
        assertEquals(p,products.search(sku,false).getFirst().id());
        assertThrows(BusinessException.class,()->products.create(manager,sku,"Khác",50000,"Test",6));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->products.create(staff,"Other","Khác",50000,"Test",6));
        assertEquals(0,stock(p));
    }
}
