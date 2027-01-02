package vn.edu.qnu.mobilehub;

import jakarta.persistence.EntityManager;
import java.util.*;
import java.util.concurrent.*;
import org.javamoney.moneta.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.salespointframework.inventory.*;
import org.salespointframework.order.Order;
import org.salespointframework.order.OrderManagement;
import org.salespointframework.payment.Cash;
import org.salespointframework.quantity.Quantity;
import org.salespointframework.useraccount.UserAccountManagement;
import org.salespointframework.useraccount.Password.UnencryptedPassword;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.inventory.InventoryService;
import vn.edu.qnu.mobilehub.sales.*;
import vn.edu.qnu.mobilehub.sales.snapshot.*;
import vn.edu.qnu.mobilehub.shared.BusinessException;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SalesIntegrityTest {
    @Autowired UserAccountManagement users;
    @Autowired Accounts accounts;
    @Autowired ProductService products;
    @Autowired InventoryService receipts;
    @Autowired UniqueInventory<UniqueInventoryItem> inventory;
    @Autowired OrderManagement<Order> orders;
    @Autowired CartService carts;
    @Autowired CheckoutService checkout;
    @Autowired OrderLineSnapshotRepository snapshots;
    @Autowired OrderLineSnapshotReader reader;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    String staff, other, manager, session;

    static String id(){return UUID.randomUUID().toString();}
    @BeforeEach void setup(){
        staff="integrity-staff-"+id();other="integrity-other-"+id();manager="integrity-manager-"+id();session="fixture-"+id();
        users.create(staff,UnencryptedPassword.of("Fixture-only"),Accounts.STAFF);
        users.create(other,UnencryptedPassword.of("Fixture-only"),Accounts.STAFF);
        users.create(manager,UnencryptedPassword.of("Fixture-only"),Accounts.MANAGER);
    }
    String product(long quantity) {
        var p=products.create(manager,"SKU-"+id(),"Original phone",125000,"Test",12);
        if(quantity>0) receipts.replenish(manager,id(),p,quantity);
        return p;
    }
    Cart cart(String actor,String p,int quantity){
        var c=new Cart();carts.change(actor,c,p,quantity,true);return c;
    }
    CartService.Quote quote(String actor,Cart c){return carts.quote(actor,session,c);}
    CheckoutService.Result confirm(String actor,String key,Cart c,CartService.Quote q){
        return checkout.confirm(actor,session,key,q.id(),c,q,false);
    }
    long stock(String p){return tx.execute(s -> products.stock(products.require(p)).getQuantity().getAmount().longValueExact());}
    long completed(String actor){
        return tx.execute(s -> orders.findBy(accounts.get(actor)).stream().filter(Order::isCompleted).count());
    }
    long saleCount(){return jdbc.queryForObject("select count(*) from sale_request where actor=?",Long.class,staff);}
    long snapshotCount(String p){return jdbc.queryForObject("select count(*) from order_line_snapshot where product_id=?",Long.class,p);}

    @Test void sameQuoteDifferentRequestIdsConcurrentCanConsumeOnlyOnceAndDifferentQuoteCanSell(){
        String p=product(5);Cart c=cart(staff,p,2);var q=quote(staff,c);
        String first=id(), second=id();
        try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
            var start=new CountDownLatch(1);
            var f1=pool.submit(()->attempt(start,staff,first,c,q));
            var f2=pool.submit(()->attempt(start,staff,second,c,q));
            start.countDown();
            String a=f1.get(15,TimeUnit.SECONDS), b=f2.get(15,TimeUnit.SECONDS);
            assertTrue((a!=null)^(b!=null));
            String committed=a!=null?a:b, key=a!=null?first:second;
            var replay=checkout.confirm(staff,session,key,q.id(),null,null,false);
            assertEquals(committed,replay.orderId());assertFalse(replay.newSale());
            assertEquals(3,stock(p));assertEquals(1,saleCount());assertEquals(1,snapshotCount(p));
            Cart newCart=cart(staff,p,1);var newQuote=quote(staff,newCart);
            assertNotEquals(committed,confirm(staff,id(),newCart,newQuote).orderId());
            assertEquals(2,stock(p));assertEquals(2,saleCount());assertEquals(2,completed(staff));
        } catch(InterruptedException | ExecutionException | TimeoutException e){throw new AssertionError(e);}
    }
    String attempt(CountDownLatch start,String actor,String key,Cart c,CartService.Quote q) throws InterruptedException {
        start.await();
        try{return confirm(actor,key,c,q).orderId();}catch(BusinessException e){return null;}
    }

    @Test void quoteRejectsWrongActorSessionCartIdentityAndRevisionEvenWhenItemsSame(){
        String p=product(5);Cart c=cart(staff,p,1);var q=quote(staff,c);
        assertThrows(BusinessException.class,()->confirm(other,id(),c,q));
        assertThrows(BusinessException.class,()->checkout.confirm(staff,"different-session",id(),q.id(),c,q,false));
        Cart otherCart=cart(staff,p,1);
        assertThrows(BusinessException.class,()->confirm(staff,id(),otherCart,q));
        carts.change(staff,c,p,2,false);carts.change(staff,c,p,1,false);
        assertThrows(BusinessException.class,()->confirm(staff,id(),c,q));
        assertEquals(5,stock(p));assertEquals(0,saleCount());
    }

    @Test void completedKeyRejectsDifferentQuoteSessionOrOutcomeAndRecoverDoesNotWrite(){
        String p=product(5);Cart c=cart(staff,p,1);var q=quote(staff,c);String key=id();
        var result=confirm(staff,key,c,q);
        assertEquals(result.orderId(),checkout.recover(staff,session,key,q.id(),null,false).orElseThrow().orderId());
        assertTrue(checkout.recover(staff,session,id(),q.id(),null,false).isEmpty());
        assertThrows(BusinessException.class,()->checkout.confirm(staff,"another-session",key,q.id(),null,null,false));
        assertThrows(BusinessException.class,()->checkout.confirm(staff,session,key,q.id(),null,null,true));
        var q2=quote(staff,cart(staff,p,1));
        assertThrows(BusinessException.class,()->checkout.confirm(staff,session,key,q2.id(),null,null,false));
        assertEquals(4,stock(p));assertEquals(1,saleCount());
    }

    @Test void priceNameAndActiveChangeRequireNewQuoteAndInactiveIsRemovedOnView(){
        String p=product(5);Cart c=cart(staff,p,1);var q=quote(staff,c);
        products.update(manager,p,"Original phone",130000,"Test",12);
        assertThrows(BusinessException.class,()->confirm(staff,id(),c,q));
        var q2=quote(staff,c);products.update(manager,p,"Renamed",130000,"Test",12);
        assertThrows(BusinessException.class,()->confirm(staff,id(),c,q2));
        var q3=quote(staff,c);products.discontinue(manager,p);
        assertThrows(BusinessException.class,()->confirm(staff,id(),c,q3));
        assertThrows(BusinessException.class,()->quote(staff,c));assertTrue(c.items().isEmpty());
        assertEquals(5,stock(p));assertEquals(0,saleCount());
    }

    @Test void missingInventoryFailsClosedForSaleAndReceipt(){
        String p=product(1);Cart c=cart(staff,p,1);var q=quote(staff,c);
        jdbc.update("delete from unique_inventory_item where product_product_id=?",p);
        try {
            assertTrue(assertThrows(BusinessException.class,()->confirm(staff,id(),c,q)).getMessage().contains("Lỗi dữ liệu"));
            assertTrue(assertThrows(BusinessException.class,()->receipts.replenish(manager,id(),p,1)).getMessage().contains("Lỗi dữ liệu"));
            assertEquals(0,jdbc.queryForObject("select count(*) from unique_inventory_item where product_product_id=?",Long.class,p));
            assertEquals(0,saleCount());assertEquals(0,snapshotCount(p));
        } finally {
            // Restore only the isolated test fixture, never the application path.
            tx.executeWithoutResult(s -> inventory.save(new UniqueInventoryItem(products.require(p),Quantity.of(1))));
        }
    }

    @Test void inventoryPageDistinguishesMissingFromZeroAndRejectsDirectReplenishment() throws Exception {
        String missing=product(1), zero=product(0);
        assertEquals(1,jdbc.update("delete from unique_inventory_item where product_product_id=?",missing));
        try {
            assertTrue(products.search("",true).stream().filter(row -> row.id().equals(missing))
                    .findFirst().orElseThrow().missingStock());
            assertEquals(0L,stock(zero));
            mvc.perform(get("/inventory").with(user(manager).roles("MANAGER")))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Thiếu mục tồn kho")))
                    .andExpect(content().string(containsString("value=\""+zero+"\"")))
                    .andExpect(content().string(not(containsString("value=\""+missing+"\""))));
            mvc.perform(get("/inventory").with(user(staff).roles("STAFF")))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Thiếu mục tồn kho")));
            mvc.perform(post("/manage/inventory/replenish").with(user(manager).roles("MANAGER")).with(csrf())
                    .param("id",missing).param("requestId",id()).param("quantity","1"))
                    .andExpect(redirectedUrl("/inventory"))
                    .andExpect(flash().attribute("error",containsString("Lỗi dữ liệu")));
            assertEquals(0L,jdbc.queryForObject("select count(*) from unique_inventory_item where product_product_id=?",Long.class,missing));
            assertEquals(0L,stock(zero));
        } finally {
            tx.executeWithoutResult(status -> inventory.save(new UniqueInventoryItem(products.require(missing),Quantity.of(1))));
        }
    }

    @Test void snapshotInsertionFailureRollsBackOrderStockAndRequestThenRetrySucceeds(){
        String p=product(5);Cart c=cart(staff,p,2);var q=quote(staff,c);String key=id();
        jdbc.execute("alter table order_line_snapshot add constraint ck_test_snapshot_failure check (product_id <> '"+p+"')");
        try {
            assertThrows(RuntimeException.class,()->confirm(staff,key,c,q));
            assertEquals(5,stock(p));assertEquals(0,completed(staff));assertEquals(0,snapshotCount(p));assertEquals(0,saleCount());
        } finally {jdbc.execute("alter table order_line_snapshot drop constraint ck_test_snapshot_failure");}
        assertTrue(confirm(staff,key,c,q).newSale());
        assertEquals(3,stock(p));assertEquals(1,snapshotCount(p));assertEquals(1,saleCount());
    }

    @Test void requestRecordFailureRollsBackAlreadyFlushedSnapshotsOrderAndInventory(){
        String p=product(5);Cart c=cart(staff,p,2);var q=quote(staff,c);String key=id();
        jdbc.execute("alter table sale_request add constraint ck_test_sale_failure check (request_id <> '"+key+"')");
        try {
            assertThrows(RuntimeException.class,()->confirm(staff,key,c,q));
            assertEquals(5,stock(p));assertEquals(0,completed(staff));assertEquals(0,snapshotCount(p));assertEquals(0,saleCount());
        } finally {jdbc.execute("alter table sale_request drop constraint ck_test_sale_failure");}
        assertTrue(confirm(staff,key,c,q).newSale());assertEquals(3,stock(p));
    }

    @Test void everyPersistedLineHasExactlyOneSnapshotAndHistoryUsesSaleTimeValues(){
        String p=product(5), p2=product(3);Cart c=cart(staff,p,2);carts.change(staff,c,p2,1,true);
        var q=quote(staff,c);String orderId=confirm(staff,id(),c,q).orderId();
        var before=snapshots.findByOrderId(orderId);
        assertEquals(2,before.size());assertEquals(2,before.stream().map(OrderLineSnapshot::getLineId).distinct().count());
        products.update(manager,p,"New name",999999,"Test",6);
        products.discontinue(manager,p);
        assertFalse(products.require(p).isActive());
        var rows=tx.execute(s -> reader.readCompleted(orders.get(Order.OrderIdentifier.of(orderId)).orElseThrow()));
        assertEquals(2,rows.size());
        var row=rows.stream().filter(x->x.productId().equals(p)).findFirst().orElseThrow();
        assertEquals(q.lines().stream().filter(x->x.id().equals(p)).findFirst().orElseThrow().sku(),row.sku());
        assertEquals("Original phone",row.name());assertEquals(125000,row.unitPrice());assertEquals(2,row.quantity());
        assertEquals(250000,row.subtotal());assertTrue(before.stream().anyMatch(x->x.getLineId().equals(row.lineId())));
    }

    @Test void legacyCompletedOrderWithoutSnapshotFailsExplicitlyWithoutCatalogFallback(){
        String p=product(2);String orderId=tx.execute(s -> {
            var product=products.require(p);var order=new Order(accounts.get(staff).getId(), Cash.CASH);
            order.addOrderLine(product,Quantity.of(1));order.addChargeLine(Money.of(0,"VND"),"fixture");
            order=orders.save(order);assertTrue(orders.payOrder(order));orders.completeOrder(order);
            return order.getId().toString();
        });
        assertEquals(1,completed(staff));assertEquals(0,snapshotCount(p));
        var error=assertThrows(BusinessException.class,()->tx.execute(s ->
                reader.readCompleted(orders.get(Order.OrderIdentifier.of(orderId)).orElseThrow())));
        assertTrue(error.getMessage().contains("Lỗi dữ liệu"));assertEquals(0,snapshotCount(p));
    }

    @Test void receiptReplayReturnsOriginalReceiptAndResultEvenAfterStockAndActiveChange(){
        String p=product(2), key=id();
        var original=receipts.replenishReceipt(manager,key,p,3);
        assertEquals(5L,original.getResultingQuantity());
        receipts.replenish(manager,id(),p,4);products.discontinue(manager,p);
        var replay=receipts.replenishReceipt(manager,key,p,3);
        assertEquals(original.getId(),replay.getId());assertEquals(original.getReceivedAt(),replay.getReceivedAt());
        assertEquals(5L,replay.getResultingQuantity());assertEquals(9,stock(p));
        assertThrows(BusinessException.class,()->receipts.replenish(manager,key,p,4));
    }

    @Test void receiptKeyIsScopedToManagerAndOperation(){
        String p=product(1), key=id();
        String secondManager="another-manager-"+id();
        users.create(secondManager,UnencryptedPassword.of("Fixture-only"),Accounts.MANAGER);
        var a=receipts.replenishReceipt(manager,key,p,2);
        var b=receipts.replenishReceipt(secondManager,key,p,3);
        assertNotEquals(a.getId(),b.getId());assertEquals(key,a.getRequestId());assertEquals(key,b.getRequestId());
        assertEquals(3L,a.getResultingQuantity());assertEquals(6L,b.getResultingQuantity());
        assertEquals(3,receipts.replenish(manager,key,p,2));assertEquals(6,stock(p));
        Cart c=cart(staff,p,1);var q=quote(staff,c);
        assertTrue(confirm(staff,key,c,q).newSale());assertEquals(5,stock(p));
    }

    @Test void unknownDatabaseResultRetainsExactCommandAndRetryDoesNotDuplicate() throws Exception{
        String p=product(3);var http=new MockHttpSession();Cart c=cart(staff,p,1);http.setAttribute("cart",c);
        mvc.perform(get("/cart").with(user(staff).roles("STAFF")).session(http)).andExpect(status().isOk());
        var q=(CartService.Quote)http.getAttribute("quote");String key=id();
        jdbc.execute("alter table sale_request add constraint ck_test_controller_uncertain check (request_id <> '"+key+"')");
        try {
            mvc.perform(post("/cart/checkout").session(http).with(user(staff).roles("STAFF")).with(csrf())
                    .param("requestId",key).param("quoteId",q.id())).andExpect(redirectedUrl("/cart"))
                    .andExpect(flash().attribute("error",containsString("Chưa xác định")));
            assertNotNull(http.getAttribute("pendingCheckout"));assertEquals(3,stock(p));assertEquals(0,saleCount());
            mvc.perform(get("/cart").session(http).with(user(staff).roles("STAFF"))).andExpect(status().isOk())
                    .andExpect(content().string(containsString(key))).andExpect(content().string(containsString("Xác minh lại cùng mã")));
            mvc.perform(post("/cart/checkout").session(http).with(user(staff).roles("STAFF")).with(csrf())
                    .param("requestId",id()).param("quoteId",q.id())).andExpect(redirectedUrl("/cart"))
                    .andExpect(flash().attribute("error",containsString("Cần xác minh")));
        } finally {jdbc.execute("alter table sale_request drop constraint ck_test_controller_uncertain");}
        var result=mvc.perform(post("/cart/checkout").session(http).with(user(staff).roles("STAFF")).with(csrf())
                    .param("requestId",key).param("quoteId",q.id())).andExpect(status().is3xxRedirection()).andReturn();
        assertTrue(result.getResponse().getRedirectedUrl().startsWith("/orders/"));
        assertNull(http.getAttribute("pendingCheckout"));assertTrue(c.items().isEmpty());assertEquals(2,stock(p));assertEquals(1,saleCount());
    }

    @Test void receiptWriteConstraintFailureRollsBackStockAndReceipt(){
        String p=product(2), key=id();
        jdbc.execute("alter table stock_receipt add constraint ck_test_receipt_failure check (request_id <> '"+key+"')");
        try {
            assertThrows(RuntimeException.class,()->receipts.replenish(manager,key,p,3));
            assertEquals(2,stock(p));assertEquals(0,jdbc.queryForObject("select count(*) from stock_receipt where request_id=?",Long.class,key));
        } finally {jdbc.execute("alter table stock_receipt drop constraint ck_test_receipt_failure");}
        assertEquals(5,receipts.replenish(manager,key,p,3));
    }

    @Test void legacyReceiptWithoutResultFailsClosed(){
        String p=product(2), key=id();
        jdbc.update("insert into stock_receipt (id,actor,product_id,sku,quantity,received_at) values (?,?,?,?,?,CURRENT_TIMESTAMP)",
                    key,manager,p,"LEGACY",1);
        assertTrue(assertThrows(BusinessException.class,()->receipts.replenish(manager,key,p,1)).getMessage().contains("Lỗi dữ liệu"));
        assertEquals(2,stock(p));
    }

    @Test void responseLostAfterActualCommitRetryWithOldKeyNeverClearsNewCart() throws Exception{
        String p=product(5);var http=new MockHttpSession();
        Cart c=cart(staff,p,1);http.setAttribute("cart",c);
        mvc.perform(get("/cart").with(user(staff).roles("STAFF")).session(http)).andExpect(status().isOk());
        var q=(CartService.Quote)http.getAttribute("quote");String key=id();
        // Commit real DB transaction, intentionally discard HTTP response and omit session cleanup.
        String orderId=checkout.confirm(staff,http.getId(),key,q.id(),c,q,false).orderId();
        mvc.perform(post("/cart/change").session(http).with(user(staff).roles("STAFF")).with(csrf())
                .param("id",p).param("quantity","2")).andExpect(redirectedUrl("/cart"));
        mvc.perform(get("/cart").session(http).with(user(staff).roles("STAFF"))).andExpect(status().isOk());
        var next=(CartService.Quote)http.getAttribute("quote");
        mvc.perform(post("/cart/checkout").session(http).with(user(staff).roles("STAFF")).with(csrf())
                .param("requestId",key).param("quoteId",q.id())).andExpect(redirectedUrl("/orders/"+orderId));
        assertEquals(2,c.items().get(p));assertEquals(next.id(),((CartService.Quote)http.getAttribute("quote")).id());
        assertEquals(4,stock(p));assertEquals(1,completed(staff));assertEquals(1,saleCount());
    }

    @Test void cleanupFailureAfterCommitReturnsSuccessDoesNotIssueFreshQuoteForSameCart() throws Exception{
        String p=product(5);var http=new MockHttpSession();
        Cart c=new Cart(){@Override public synchronized boolean clearIfRevision(String id,long revision){throw new IllegalStateException("fixture cleanup failure");}};
        carts.change(staff,c,p,1,true);http.setAttribute("cart",c);
        mvc.perform(get("/cart").with(user(staff).roles("STAFF")).session(http)).andExpect(status().isOk());
        var q=(CartService.Quote)http.getAttribute("quote");String key=id();
        var result=mvc.perform(post("/cart/checkout").session(http).with(user(staff).roles("STAFF")).with(csrf())
                .param("requestId",key).param("quoteId",q.id())).andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("success",containsString("Đơn đã lưu"))).andReturn();
        assertTrue(result.getResponse().getRedirectedUrl().startsWith("/orders/"));
        assertEquals(4,stock(p));assertEquals(1,completed(staff));assertEquals(1,c.items().get(p));
        mvc.perform(get("/cart").session(http).with(user(staff).roles("STAFF"))).andExpect(status().isOk());
        assertEquals(q.id(),((CartService.Quote)http.getAttribute("quote")).id());
        mvc.perform(post("/cart/checkout").session(http).with(user(staff).roles("STAFF")).with(csrf())
                .param("requestId",id()).param("quoteId",q.id())).andExpect(redirectedUrl("/cart")).andExpect(flash().attributeExists("error"));
        assertEquals(4,stock(p));assertEquals(1,saleCount());
    }

    @Test void unchangedCartTwoTabsUseSameQuoteAndOnlyOneSale() throws Exception {
        String p=product(5);var http=new MockHttpSession();Cart c=cart(staff,p,2);http.setAttribute("cart",c);
        mvc.perform(get("/cart").session(http).with(user(staff).roles("STAFF"))).andExpect(status().isOk());
        var first=(CartService.Quote)http.getAttribute("quote");
        assertNotNull(first);
        mvc.perform(get("/cart").session(http).with(user(staff).roles("STAFF"))).andExpect(status().isOk());
        assertEquals(first,http.getAttribute("quote"));
        // Updating the exact same quantity is not a meaningful change.
        mvc.perform(post("/cart/change").session(http).with(user(staff).roles("STAFF")).with(csrf())
                .param("id",p).param("quantity","2")).andExpect(redirectedUrl("/cart"));
        mvc.perform(get("/cart").session(http).with(user(staff).roles("STAFF"))).andExpect(status().isOk());
        assertEquals(first,http.getAttribute("quote"));
        var sold=mvc.perform(post("/cart/checkout").session(http).with(user(staff).roles("STAFF")).with(csrf())
                .param("requestId",first.id()).param("quoteId",first.id())).andExpect(status().is3xxRedirection()).andReturn();
        String order=sold.getResponse().getRedirectedUrl();assertTrue(order.startsWith("/orders/"));
        mvc.perform(post("/cart/checkout").session(http).with(user(staff).roles("STAFF")).with(csrf())
                .param("requestId",first.id()).param("quoteId",first.id())).andExpect(redirectedUrl(order));
        mvc.perform(post("/cart/checkout").session(http).with(user(staff).roles("STAFF")).with(csrf())
                .param("requestId",id()).param("quoteId",first.id())).andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attributeExists("error"));
        assertEquals(3,stock(p));assertEquals(1,saleCount());assertEquals(1,completed(staff));
        assertTrue(c.items().isEmpty());
        mvc.perform(get("/cart").session(http).with(user(staff).roles("STAFF"))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("name=\"quoteId\""))));
        assertNull(http.getAttribute("quote"));
    }

    @Test void observedCatalogChangesAdvanceRevisionAndOldQuoteCannotBecomeValidAgain(){
        String p=product(5);Cart c=cart(staff,p,1);var first=quote(staff,c);
        assertEquals(first,quote(staff,c));
        products.update(manager,p,"Renamed",130000,"Test",12);
        var second=quote(staff,c);
        assertNotEquals(first.id(),second.id());assertTrue(second.revision()>first.revision());
        assertEquals(130000,second.total());assertEquals(second,quote(staff,c));
        // Restoring price and name must not resurrect a previously invalidated quote.
        products.update(manager,p,"Original phone",125000,"Test",12);
        var third=quote(staff,c);assertNotEquals(first.id(),third.id());assertTrue(third.revision()>second.revision());
        assertThrows(BusinessException.class,()->confirm(staff,id(),c,first));
        assertThrows(BusinessException.class,()->confirm(staff,id(),c,second));
        carts.change(staff,c,p,2,false);var fourth=quote(staff,c);
        assertNotEquals(third.id(),fourth.id());assertTrue(fourth.revision()>third.revision());
        assertEquals(250000,fourth.total());assertThrows(BusinessException.class,()->confirm(staff,id(),c,third));
        assertEquals(5,stock(p));assertEquals(0,saleCount());
    }

    @Test void emptyCartIssuesNoQuoteAndSameContentsAfterRemovalGetNewIdentity() throws Exception {
        Cart c=new Cart();assertNull(quote(staff,c));
        var http=new MockHttpSession();http.setAttribute("cart",c);
        mvc.perform(get("/cart").session(http).with(user(staff).roles("STAFF"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Giỏ hàng đang trống")))
                .andExpect(content().string(not(containsString("name=\"quoteId\""))));
        assertNull(http.getAttribute("quote"));
        String p=product(4);carts.change(staff,c,p,1,true);var first=quote(staff,c);
        c.remove(p);assertNull(quote(staff,c));carts.change(staff,c,p,1,true);var second=quote(staff,c);
        assertNotEquals(first.id(),second.id());assertTrue(second.revision()>first.revision());
        assertThrows(BusinessException.class,()->confirm(staff,id(),c,first));assertEquals(4,stock(p));
    }

    @Test void quoteCacheCannotCrossActorOrSession(){
        String p=product(3);Cart c=cart(staff,p,1);var first=quote(staff,c);
        var newSession=carts.quote(staff,"another-session",c);
        assertNotEquals(first.id(),newSession.id());assertTrue(newSession.revision()>first.revision());
        var newActor=carts.quote(other,"another-session",c);
        assertNotEquals(newSession.id(),newActor.id());assertNotEquals(newSession.actorId(),newActor.actorId());
        assertTrue(newActor.revision()>newSession.revision());
        assertThrows(BusinessException.class,()->confirm(staff,id(),c,first));
        assertEquals(3,stock(p));assertEquals(0,saleCount());
    }

    @Test void receiptHistoryShowsOriginalResultAndReplayClearlyAfterReload() throws Exception {
        String p=product(5),key=id();
        var http=new MockHttpSession();
        mvc.perform(post("/manage/inventory/replenish").session(http).with(user(manager).roles("MANAGER")).with(csrf())
                .param("id",p).param("requestId",key).param("quantity","3"))
                .andExpect(redirectedUrl("/inventory")).andExpect(flash().attribute("success",containsString("Nhập hàng thành công")));
        String receiptId=jdbc.queryForObject("select id from stock_receipt where request_id=?",String.class,key);
        receipts.replenish(manager,id(),p,2);assertEquals(10,stock(p));
        mvc.perform(post("/manage/inventory/replenish").session(http).with(user(manager).roles("MANAGER")).with(csrf())
                .param("id",p).param("requestId",key).param("quantity","3"))
                .andExpect(redirectedUrl("/inventory"))
                .andExpect(flash().attribute("success",containsString("Đã xác minh phiếu nhập cũ; không nhập thêm")))
                .andExpect(flash().attribute("success",containsString("Tồn sau phiếu: 8")))
                .andExpect(flash().attribute("success",containsString(receiptId)));
        assertEquals(10,stock(p));assertEquals(1,jdbc.queryForObject("select count(*) from stock_receipt where request_id=?",Long.class,key));
        String legacy=id();jdbc.update("insert into stock_receipt (id,actor,product_id,sku,quantity,received_at) values (?,?,?,?,?,CURRENT_TIMESTAMP)",
                legacy,manager,p,"LEGACY",1);
        String page=mvc.perform(get("/inventory").session(http).with(user(manager).roles("MANAGER")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Tồn ngay sau phiếu")))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String row=receiptRow(page,receiptId), legacyRow=receiptRow(page,legacy);
        assertTrue(row.contains("inv-receipt-result") && row.contains(">8</span>"),row);
        assertTrue(legacyRow.contains("Chưa có dữ liệu"),legacyRow);
        assertFalse(legacyRow.contains(">10</span>"));
        mvc.perform(get("/inventory").with(user(staff).roles("STAFF"))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Tồn ngay sau phiếu"))));
    }

    private String receiptRow(String page,String receiptId){
        // A replay flash can mention the same receipt ID before the history table.
        var rows=java.util.regex.Pattern.compile("<tr\\b[^>]*>.*?</tr>",java.util.regex.Pattern.DOTALL).matcher(page);
        while(rows.find()) if(rows.group().contains(receiptId) && rows.group().contains("inv-receipt-result")) return rows.group();
        fail("Receipt history row not rendered: "+receiptId);return "";
    }

    @Test void permissionsAreEnforcedAtServiceAndHttpBoundary() throws Exception{
        String p=product(3);Cart c=cart(staff,p,1);var q=quote(staff,c);
        assertThrows(AccessDeniedException.class,()->carts.change(manager,c,p,1,true));
        assertThrows(AccessDeniedException.class,()->carts.quote(manager,session,c));
        assertThrows(AccessDeniedException.class,()->checkout.confirm(manager,session,id(),q.id(),c,q,false));
        assertThrows(AccessDeniedException.class,()->receipts.replenish(staff,id(),p,1));
        mvc.perform(post("/cart/checkout").with(user(manager).roles("MANAGER")).with(csrf()).param("requestId",id()))
                .andExpect(status().isForbidden());
        assertEquals(3,stock(p));assertEquals(0,saleCount());
    }
}
