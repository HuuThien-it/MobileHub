package vn.edu.qnu.mobilehub;

import org.junit.jupiter.api.Test;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.order.OrderManagement;
import org.salespointframework.useraccount.UserAccountManagement;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FoundationTest {
    @Autowired ApplicationContext context;
    @Autowired MockMvc mvc;

    @Test
    void salespointServicesAreAvailable() {
        assertFalse(context.getBeansOfType(UniqueInventory.class).isEmpty());
        assertFalse(context.getBeansOfType(OrderManagement.class).isEmpty());
        assertFalse(context.getBeansOfType(UserAccountManagement.class).isEmpty());
    }

    @Test
    void homePageLoads() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"));
    }

    @Test
    void anonymousCannotAccessProtectedPaths() throws Exception {
        mvc.perform(get("/internal/example"))
                .andExpect(status().is3xxRedirection());
    }
}
