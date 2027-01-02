package vn.edu.qnu.mobilehub;

import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.salespointframework.useraccount.UserAccountManagement;
import org.salespointframework.useraccount.Password.UnencryptedPassword;
import vn.edu.qnu.mobilehub.account.Accounts;
import vn.edu.qnu.mobilehub.catalog.ProductService;
import vn.edu.qnu.mobilehub.inventory.InventoryService;
import vn.edu.qnu.mobilehub.sales.*;
import vn.edu.qnu.mobilehub.shared.BusinessException;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named="MOBILEHUB_MYSQL_QA", matches="true")
class MySqlIsolationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired UserAccountManagement users;
    @Autowired ProductService products;
    @Autowired InventoryService inventory;
    @Autowired CartService carts;
    @Autowired CheckoutService checkout;
    String manager;
    static String id() { return UUID.randomUUID().toString(); }

    @BeforeEach void setup() {
        assertEquals("mobilehub_mysql_qa", jdbc.queryForObject("SELECT DATABASE()", String.class));
        String version=jdbc.queryForObject("SELECT VERSION()",String.class);
        assertTrue(version.startsWith("8.0.") && !version.toLowerCase().contains("mariadb"),version);
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND engine <> 'InnoDB'",Long.class));
        manager="mysql-qa-manager-"+id();
        users.create(manager,UnencryptedPassword.of("IsolatedFixtureOnly"),Accounts.MANAGER);
    }

    String product(int quantity) {
        String p=products.create(manager,"QA-"+id(),"Synthetic device",125000,"Fixture",12);
        inventory.replenish(manager,id(),p,quantity);
        return p;
    }
    long stock(String p) {
        return products.search("",true).stream().filter(row->row.id().equals(p)).findFirst().orElseThrow().stock();
    }
    record Command(String actor,String session,String key,Cart cart,CartService.Quote quote) {}
    Command command(String p) {
        String actor="mysql-qa-staff-"+id(),session=id();
        users.create(actor,UnencryptedPassword.of("IsolatedFixtureOnly"),Accounts.STAFF);
        Cart c=new Cart();
        carts.change(actor,c,p,1,true);
        return new Command(actor,session,id(),c,carts.quote(actor,session,c));
    }
    String sell(Command c) {
        return checkout.confirm(c.actor,c.session,c.key,c.quote.id(),c.cart,c.quote,false).orderId();
    }
    @Test void eightConcurrentBuyersExactlyThreeOrdersAndSnapshots() throws Exception {
        String p=product(3);
        List<Command> commands=new ArrayList<>();
        for(int i=0;i<8;i++) commands.add(command(p));
        CountDownLatch start=new CountDownLatch(1);
        Set<String> successes=new HashSet<>();
        try(var threads=Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<String>> futures=new ArrayList<>();
            for(var c:commands) futures.add(threads.submit(()->{
                start.await();
                try{return sell(c);}catch(BusinessException e){
                    assertTrue(e.getMessage().contains("Tồn kho không đủ"),e.getMessage());return null;
                }
            }));
            start.countDown();
            for(var f:futures){String v=f.get(45,TimeUnit.SECONDS);if(v!=null)assertTrue(successes.add(v));}
        }
        assertEquals(3,successes.size());assertEquals(0,stock(p));
        assertEquals(3L,jdbc.queryForObject("SELECT COUNT(*) FROM order_line_snapshot WHERE product_id=?",Long.class,p));
        assertEquals(3L,jdbc.queryForObject("SELECT COUNT(*) FROM sale_request r JOIN order_line_snapshot s ON r.order_id=s.order_id WHERE s.product_id=?",Long.class,p));
        for(String order:successes) assertEquals("COMPLETED",jdbc.queryForObject("SELECT order_status FROM orders WHERE order_id=?",String.class,order));
    }
    @Test void sixConcurrentReceiptRetriesCommitExactlyOnce() throws Exception {
        String p=product(1),key=id(); CountDownLatch start=new CountDownLatch(1);
        Set<String> ids=new HashSet<>();
        try(var threads=Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<String>> futures=new ArrayList<>();
            for(int i=0;i<6;i++)futures.add(threads.submit(()->{
                start.await();var r=inventory.replenishReceipt(manager,key,p,4);
                assertEquals(5L,r.getResultingQuantity());return r.getId();
            }));
            start.countDown();
            for(var f:futures)ids.add(f.get(45,TimeUnit.SECONDS));
        }
        assertEquals(1,ids.size());assertEquals(5,stock(p));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM stock_receipt WHERE request_id=?",Long.class,key));
    }
    @Test void saleAndReplenishmentShareSameDatabaseLock() throws Exception {
        String p=product(1),key=id(); var c=command(p);CountDownLatch start=new CountDownLatch(1);
        try(var threads=Executors.newVirtualThreadPerTaskExecutor()){
            var sale=threads.submit(()->{start.await();return sell(c);});
            var receipt=threads.submit(()->{start.await();return inventory.replenishReceipt(manager,key,p,2);});
            start.countDown();
            String order=sale.get(45,TimeUnit.SECONDS);var r=receipt.get(45,TimeUnit.SECONDS);
            assertTrue(Set.of(2L,3L).contains(r.getResultingQuantity()));
            assertEquals(2,stock(p));assertEquals("COMPLETED",jdbc.queryForObject("SELECT order_status FROM orders WHERE order_id=?",String.class,order));
            assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM order_line_snapshot WHERE order_id=?",Long.class,order));
            assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM stock_receipt WHERE request_id=?",Long.class,key));
        }
    }
}
