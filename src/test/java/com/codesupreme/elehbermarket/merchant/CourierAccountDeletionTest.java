package com.codesupreme.elehbermarket.merchant;

import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.model.courier.Courier;
import com.codesupreme.elehbermarket.model.order.Order;
import com.codesupreme.elehbermarket.push.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "server.ssl.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:courier-deletion;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class CourierAccountDeletionTest {
    @Autowired MockMvc mvc;
    @Autowired CourierRepository couriers;
    @Autowired OrderRepository orders;
    @Autowired AppSessionRepository sessions;
    @Autowired PushDeviceRepository devices;
    @Autowired MarketAlertRepository alerts;
    @Autowired PushReceiptRepository receipts;
    @Autowired AppAuth auth;
    @Autowired EntityManager em;
    Courier courier, other;
    String token;

    @BeforeEach
    void setup() {
        courier = couriers.saveAndFlush(Courier.builder().fullName("Disposable courier")
                .phone("0500000001").password("test-password").imageUrl("personal-photo")
                .isDisable(false).build());
        other = couriers.saveAndFlush(Courier.builder().fullName("Keep courier")
                .phone("0500000002").password("keep-password").isDisable(false).build());
        token = auth.issue("COURIER", courier.getId());
    }

    private MarketAlert alert(String role, Long owner) {
        var a = new MarketAlert();
        a.setRole(role); a.setOwnerId(owner); a.setEvent("TEST");
        a.setTitle("Test"); a.setMessage("Test"); a.setCreatedAt(Instant.now());
        a.setNextAttemptAt(Instant.now());
        return alerts.saveAndFlush(a);
    }

    private void device(String role, Long owner, String value) {
        var d = new PushDevice();
        d.setTokenHash(MerchantAuth.digest(value)); d.setToken(value);
        d.setRole(role); d.setOwnerId(owner); d.setPlatform("ios");
        d.setSessionHash(MerchantAuth.digest(token)); d.setUpdatedAt(Instant.now());
        devices.saveAndFlush(d);
    }

    @Test
    void releasedClientRequestKeepsAccountAndHistoryAndRevokesAllAccess() throws Exception {
        auth.issue("COURIER", courier.getId());
        String otherToken = auth.issue("COURIER", other.getId());
        var history = orders.saveAndFlush(Order.builder().courierId(courier.getId())
                .customerId(900L).status("DELIVERED").price(12.5).products(List.of()).build());
        var ownedAlert = alert("COURIER", courier.getId());
        var customerAlert = alert("CUSTOMER", courier.getId());
        receipts.saveAndFlush(new PushReceipt(ownedAlert.getId() + ":device"));
        receipts.saveAndFlush(new PushReceipt(customerAlert.getId() + ":device"));
        device("COURIER", courier.getId(), "delete-device");
        device("COURIER", other.getId(), "keep-device");
        device("CUSTOMER", courier.getId(), "customer-device");

        mvc.perform(put("/api/v9/courier/" + courier.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"isDisable\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isDisable").value(true))
                .andExpect(jsonPath("$.phone").doesNotExist());
        em.flush(); em.clear();

        assertTrue(couriers.findById(courier.getId()).orElseThrow().getIsDisable());
        assertTrue(couriers.existsById(other.getId()));
        assertTrue(couriers.findByPhoneAndPassword("0500000001", "test-password").isPresent());
        assertFalse(sessions.existsById(MerchantAuth.digest(token)));
        assertTrue(sessions.existsById(MerchantAuth.digest(otherToken)));
        assertTrue(devices.findByRoleAndOwnerId("COURIER", courier.getId()).isEmpty());
        assertEquals(1, devices.findByRoleAndOwnerId("CUSTOMER", courier.getId()).size());
        assertEquals(1, devices.findByRoleAndOwnerId("COURIER", other.getId()).size());
        assertTrue(alerts.existsById(ownedAlert.getId()));
        assertTrue(alerts.existsById(customerAlert.getId()));
        assertTrue(receipts.existsById(ownedAlert.getId() + ":device"));
        assertTrue(receipts.existsById(customerAlert.getId() + ":device"));
        var retainedOrder = orders.findById(history.getId()).orElseThrow();
        assertEquals(courier.getId(),retainedOrder.getCourierId());
        assertEquals("DELIVERED", retainedOrder.getStatus());
        assertEquals(12.5, retainedOrder.getPrice());
        mvc.perform(get("/api/v9/courier/" + courier.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v9/courier/login").param("phone", "0500000001")
                        .param("password", "test-password"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anotherAccountCannotTriggerDeletion() throws Exception {
        mvc.perform(put("/api/v9/courier/" + other.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"isDisable\":true}"))
                .andExpect(status().isForbidden());
        assertTrue(couriers.existsById(other.getId()));
    }

    @Test
    void activeDeliveryMustBeCompletedBeforeDeletion() throws Exception {
        var active = orders.saveAndFlush(Order.builder().courierId(courier.getId())
                .status("DELIVERING").products(List.of()).build());
        mvc.perform(put("/api/v9/courier/" + courier.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"isDisable\":true}"))
                .andExpect(status().isConflict());
        assertTrue(couriers.existsById(courier.getId()));
        assertTrue(sessions.existsById(MerchantAuth.digest(token)));
        assertEquals(courier.getId(), orders.findById(active.getId()).orElseThrow().getCourierId());
    }
}
