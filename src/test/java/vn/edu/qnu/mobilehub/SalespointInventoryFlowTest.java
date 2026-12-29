package vn.edu.qnu.mobilehub;

import jakarta.persistence.EntityManager;
import javax.money.MonetaryException;
import org.javamoney.moneta.Money;
import org.junit.jupiter.api.Test;
import org.salespointframework.catalog.Catalog;
import org.salespointframework.catalog.Product;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.order.Order;
import org.salespointframework.order.OrderManagement;
import org.salespointframework.payment.Cash;
import org.salespointframework.quantity.Quantity;
import org.salespointframework.useraccount.Password.UnencryptedPassword;
import org.salespointframework.useraccount.Role;
import org.salespointframework.useraccount.UserAccountManagement;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SalespointInventoryFlowTest {
    @Autowired Catalog<Product> catalog;
    @Autowired UniqueInventory<UniqueInventoryItem> inventory;
    @Autowired UserAccountManagement users;
    @Autowired OrderManagement<Order> orders;
    @Autowired EntityManager entityManager;

    @Test
    void salespointDefaultOrderTotalHasVndLimitation() {
        var product = new Product("Điện thoại kiểm thử VND", Money.of(100000, "VND"));
        var seller = users.create("fixture-" + UUID.randomUUID(),
                UnencryptedPassword.of(UUID.randomUUID().toString()), Role.of("STAFF"));
        var order = new Order(seller.getId(), Cash.CASH);
        order.addOrderLine(product, Quantity.of(2));
        assertThrows(MonetaryException.class, order::getTotal);
    }

    @Test
    void completingPaidOrderDecreasesUniqueStockOnce() {
        var product = catalog.save(new Product("Điện thoại kiểm thử", Money.of(100, "EUR")));
        inventory.save(new UniqueInventoryItem(product, Quantity.of(5)));
        var seller = users.create("fixture-" + UUID.randomUUID(),
                UnencryptedPassword.of(UUID.randomUUID().toString()), Role.of("STAFF"));
        entityManager.flush();

        var order = new Order(seller.getId(), Cash.CASH);
        order.addOrderLine(product, Quantity.of(2));
        order = orders.save(order);
        assertTrue(orders.payOrder(order));
        orders.completeOrder(order);

        entityManager.flush();
        entityManager.clear();

        assertTrue(orders.get(order.getId()).orElseThrow().isCompleted());
        assertEquals(Quantity.of(3),
                inventory.findByProductIdentifier(product.getId()).orElseThrow().getQuantity());
    }
}
