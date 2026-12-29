package com.codesupreme.elehbermarket.shopping;

import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import com.codesupreme.elehbermarket.dao.customer.CustomerRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.merchant.AppAuth;
import com.codesupreme.elehbermarket.merchant.MerchantAuth;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.codesupreme.elehbermarket.model.courier.Courier;
import com.codesupreme.elehbermarket.model.customer.Customer;
import com.codesupreme.elehbermarket.push.MarketAlertRepository;
import com.codesupreme.elehbermarket.service.impl.order.OrderExpiry;
import com.codesupreme.elehbermarket.service.impl.order.ShoppingOrders;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
    "market.merchant-enabled=false","market.firebase-credentials=",
    "server.ssl.enabled=false","spring.datasource.url=jdbc:h2:mem:shopflow;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa",
    "spring.datasource.password=","spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc
class ShoppingFlowTest {
    private static final String ADMIN_KEY = UUID.randomUUID().toString();
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("market.admin-app-key-hash", () -> MerchantAuth.digest(ADMIN_KEY));
    }
    @org.springframework.boot.test.mock.mockito.MockBean
    com.codesupreme.elehbermarket.verification.PrivateImages images;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CustomerRepository customers;
    @Autowired CourierRepository couriers;
    @Autowired OrderRepository orders;
    @Autowired MarketAlertRepository alerts;
    @Autowired OrderExpiry expiry;
    @Autowired ShoppingOrders shopping;
    @Autowired AppAuth auth;
    String user, stranger, first, second;
    Long customerId, firstId, secondId;

    @BeforeEach void setup() {
        customerId = customers.save(Customer.builder().phone("0500000011").fullName("Buyer").isDisable(false).build()).getId();
        var other = customers.save(Customer.builder().fullName("Other").isDisable(false).build());
        firstId = couriers.save(Courier.builder().phone("0500000022").fullName("One").isDisable(false).build()).getId();
        secondId = couriers.save(Courier.builder().phone("0500000033").fullName("Two").isDisable(false).build()).getId();
        user = "Bearer " + auth.issue("CUSTOMER", customerId);
        stranger = "Bearer " + auth.issue("CUSTOMER", other.getId());
        first = "Bearer " + auth.issue("COURIER", firstId);
        second = "Bearer " + auth.issue("COURIER", secondId);
    }

    Map<String,Object> input() {
        return new HashMap<>(Map.of("requestId",UUID.randomUUID().toString(),"description","2 çörək, 1 litr kola",
            "building","10A","block","2","floor","5","blockCode","0055","deliveryFeeAccepted",true,
            "customerId",-45,"price",22,"status","DELIVERED"));
    }

    JsonNode submit(Map<String,Object> data) throws Exception {
        var response = mvc.perform(post("/api/v9/order").header("Authorization",user)
            .contentType("application/json").content(json.writeValueAsBytes(data)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.customerId").value(customerId.intValue()))
            .andExpect(jsonPath("$.status").value("CONFIRMED")).andExpect(jsonPath("$.deliveryFee").value(1))
            .andExpect(jsonPath("$.price").isEmpty()).andExpect(jsonPath("$.preparationStatus").value("READY"))
            .andExpect(jsonPath("$.blockCode").value("0055")).andReturn().getResponse();
        return json.readTree(response.getContentAsByteArray());
    }
    String order() throws Exception { return "/api/v9/order/" + submit(input()).get("id").asLong(); }
    int pickup(String path, String token) throws Exception {
        return mvc.perform(put(path).header("Authorization",token).contentType("application/json")
            .content("{\"status\":\"DELIVERING\"}")).andReturn().getResponse().getStatus();
    }
    long count(Long id,String role,Long owner,String event) {
        return alerts.findByRoleAndOwnerId(role,owner).stream()
            .filter(a->id.equals(a.getOrderId()) && event.equals(a.getEvent())).count();
    }

    @Test void noMerchantOrLegacyCheckoutWhilePaused() throws Exception {
        mvc.perform(get("/api/v9/merchant/me")).andExpect(status().isGone());
        mvc.perform(post("/api/v9/merchant/register").contentType("application/json").content("{}")).andExpect(status().isGone());
        mvc.perform(get("/api/v9/push/inbox?role=MERCHANT")).andExpect(status().isGone());
        mvc.perform(post("/api/v9/order").header("Authorization",user).contentType("application/json")
            .content("{\"products\":[{\"productId\":1}]}")).andExpect(status().isGone());
    }

    @Test void validatesInputsAndRejectsForgedRole() throws Exception {
        for (var key : List.of("building","block","floor","description","deliveryFeeAccepted")) {
            var invalid=input();
            invalid.remove(key);
            mvc.perform(post("/api/v9/order").header("Authorization",user).contentType("application/json")
                .content(json.writeValueAsBytes(invalid))).andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/v9/order").header("Authorization",first).contentType("application/json")
            .content(json.writeValueAsBytes(input()))).andExpect(status().isForbidden());
    }

    @Test void retriesAndAssignmentsKeepContactPrivate() throws Exception {
        var data = input();
        var created = submit(data);
        long id = created.get("id").asLong();
        assertEquals(id, submit(data).get("id").asLong());
        assertEquals(240, Instant.parse(created.get("expiresAt").asText()).getEpochSecond()
            - Instant.parse(created.get("date").asText()).getEpochSecond());
        for (long c : List.of(firstId,secondId)) assertEquals(1,count(id,"COURIER",c,"READY"));
        assertEquals(1,count(id,"CUSTOMER",customerId,"CREATED"));
        var path = "/api/v9/order/"+id;
        mvc.perform(get(path).header("Authorization",stranger)).andExpect(status().isNotFound());
        mvc.perform(get(path).header("Authorization",first)).andExpect(status().isOk())
            .andExpect(jsonPath("$.blockCode").isEmpty()).andExpect(jsonPath("$.customerPhone").isEmpty())
            .andExpect(jsonPath("$.address").value("Bina 10A, blok 2, mərtəbə 5"));
        mvc.perform(get("/api/v9/customer/"+customerId).header("Authorization",first)).andExpect(status().isNotFound());
        mvc.perform(get(path+"/messages").header("Authorization",first)).andExpect(status().isNotFound());
        assertEquals(200,pickup(path,first));
        assertEquals(1,count(id,"CUSTOMER",customerId,"DELIVERING"));
        mvc.perform(get(path).header("Authorization",second)).andExpect(status().isNotFound());
        mvc.perform(get(path).header("Authorization",first)).andExpect(jsonPath("$.blockCode").value("0055"))
            .andExpect(jsonPath("$.customerPhone").value("0500000011"));
        mvc.perform(get(path).header("Authorization",user)).andExpect(jsonPath("$.courierPhone").value("0500000022"));
    }

    @Test void cannotDisableEitherParticipantWithActiveOrder() throws Exception {
        String path = order();
        String disable = "{\"isDisable\":true}";
        mvc.perform(put("/api/v9/customer/"+customerId).header("Authorization",user)
            .contentType("application/json").content(disable)).andExpect(status().isConflict());
        assertEquals(200, pickup(path, first));
        for (String account : List.of("customers/"+customerId,"couriers/"+firstId)) {
            mvc.perform(put("/api/v9/admin/"+account).header("X-Admin-App-Key",ADMIN_KEY)
                .contentType("application/json").content(disable)).andExpect(status().isConflict());
        }
        mvc.perform(post(path+"/cancel").header("Authorization",first)).andExpect(status().isOk());
        mvc.perform(put("/api/v9/admin/couriers/"+firstId).header("X-Admin-App-Key",ADMIN_KEY)
            .contentType("application/json").content(disable)).andExpect(status().isOk());
        mvc.perform(put("/api/v9/customer/"+customerId).header("Authorization",user)
            .contentType("application/json").content(disable)).andExpect(status().isOk());
    }

    @Test void simultaneousPickupHasOneWinner() throws Exception {
        var path = order();
        var barrier = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var a = pool.submit(()->{barrier.await(); return pickup(path,first);});
            var b = pool.submit(()->{barrier.await(); return pickup(path,second);});
            var results = new ArrayList<>(List.of(a.get(15, TimeUnit.SECONDS),b.get(15, TimeUnit.SECONDS)));
            Collections.sort(results);
            assertEquals(List.of(200,409),results);
        } finally { pool.shutdownNow(); }
    }

    @Test void bothParticipantsCanCancelWhileCourierHasMultipleOrders() throws Exception {
        var one=order();
        var two=order();
        assertEquals(200,pickup(one,first));
        assertEquals(200,pickup(two,first));
        for (String unauthorized : List.of(stranger,second))
            mvc.perform(post(one+"/cancel").header("Authorization",unauthorized)).andExpect(status().isNotFound());
        mvc.perform(post(one+"/cancel").header("Authorization",first)).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(post(two+"/cancel").header("Authorization",user)).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(post(two+"/cancel").header("Authorization",user)).andExpect(status().isConflict());
        var unassigned=order();
        mvc.perform(post(unassigned+"/cancel").header("Authorization",second)).andExpect(status().isNotFound());
        mvc.perform(post(unassigned+"/cancel").header("Authorization",user)).andExpect(status().isOk());
    }

    @Test void cancellationSurvivesLatePickupAndDoesNotAffectAssignedOrders() throws Exception {
        long expired = submit(input()).get("id").asLong();
        long active = submit(input()).get("id").asLong();
        assertEquals(200,pickup("/api/v9/order/"+active,first));
        for (long id : List.of(expired,active)) {
            var o = orders.findById(id).orElseThrow();
            o.setExpiresAt(Instant.now().minusSeconds(1));
            orders.saveAndFlush(o);
        }
        assertEquals(409,pickup("/api/v9/order/"+expired,second));
        expiry.sweep();
        shopping.expire(active);
        shopping.expire(expired);
        assertEquals("NO_COURIER",orders.findById(expired).orElseThrow().getCancelCode());
        assertEquals("CANCELLED",orders.findById(expired).orElseThrow().getStatus());
        assertEquals("DELIVERING",orders.findById(active).orElseThrow().getStatus());
        assertEquals(1,count(expired,"CUSTOMER",customerId,"CANCELLED"));
        assertFalse(orders.courierFeed(secondId,Instant.now()).stream().anyMatch(o -> o.getId().equals(expired)));
    }

    @Test void declineOnlyHidesOneOfferAndReceiptIsPrivate() throws Exception {
        var data=input();
        data.put("courierNote","wait here");
        long id=submit(data).get("id").asLong();
        String path="/api/v9/order/"+id;
        mvc.perform(get(path).header("Authorization",first)).andExpect(jsonPath("$.courierNote").isEmpty());
        mvc.perform(post(path+"/decline").header("Authorization",first)).andExpect(status().is2xxSuccessful());
        assertFalse(orders.courierFeed(firstId,Instant.now()).stream().anyMatch(o->o.getId().equals(id)));
        assertTrue(orders.courierFeed(secondId,Instant.now()).stream().anyMatch(o->o.getId().equals(id)));
        assertNotEquals(200,pickup(path,first));
        assertEquals(200,pickup(path,second));
        mvc.perform(get(path).header("Authorization",second)).andExpect(jsonPath("$.courierNote").value("wait here"));
        String receipt=path+"/receipt";
        org.mockito.Mockito.when(images.upload("bytes")).thenReturn("private");
        org.mockito.Mockito.when(images.read("private")).thenReturn("bytes");
        mvc.perform(post(receipt).header("Authorization",second).contentType("application/json")
            .content("{\"image\":\"bytes\"}")).andExpect(status().isOk());
        for(String token:List.of(user,second)) mvc.perform(get(receipt).header("Authorization",token))
            .andExpect(jsonPath("$.image").value("bytes"));
        for(String token:List.of(stranger,first)) mvc.perform(get(receipt).header("Authorization",token))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/v9/admin/orders/"+id+"/receipt").header("X-Admin-App-Key",ADMIN_KEY))
            .andExpect(jsonPath("$.image").value("bytes"));
        mvc.perform(get("/api/v9/admin/orders/"+id+"/receipt")).andExpect(status().is4xxClientError());
    }

    @Test void deactivationPreservesBothAccountsAndOnlyAdminCanRestore() throws Exception {
        for(var role:List.of("customer","courier")) {
            boolean buyer=role.equals("customer");
            long id=buyer?customerId:firstId;
            String token=buyer?user:first;
            var path="/api/v9/"+role+"/"+id;
            var admin="/api/v9/admin/"+role+"s/"+id;
            mvc.perform(put(path).header("Authorization",token).contentType("application/json").content("{\"isDisable\":true}"))
                .andExpect(status().isOk());
            mvc.perform(get(admin).header("X-Admin-App-Key",ADMIN_KEY)).andExpect(jsonPath("$.isDisable").value(true))
                .andExpect(jsonPath("$.fullName").value(buyer?"Buyer":"One"));
            mvc.perform(put(admin).header("X-Admin-App-Key",ADMIN_KEY).contentType("application/json").content("{\"isDisable\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isDisable").value(false));
            mvc.perform(get(path).header("Authorization",token)).andExpect(status().isUnauthorized());
        }
    }

    @Test void cannotTakeOrdersUntilApproved() throws Exception {
        var c=couriers.findById(firstId).orElseThrow();
        c.setVerificationStatus("REQUIRED");
        couriers.saveAndFlush(c);
        var path=order();
        String review="/api/v9/verification";
        String manage="/api/v9/admin/couriers/"+firstId+"/verification";
        assertEquals(403,pickup(path,first));
        mvc.perform(post(review+"/approve").header("Authorization",first)).andExpect(status().isForbidden());
        mvc.perform(post(review+"/submit").header("Authorization",first)).andExpect(status().isConflict());
        org.mockito.Mockito.when(images.upload("sample")).thenReturn("private");
        for(String slot:List.of("front","back","selfie")) mvc.perform(post(review+"/photo/"+slot)
            .header("Authorization",first).contentType("application/json").content("{\"image\":\"sample\"}"))
            .andExpect(status().isOk());
        mvc.perform(post(review+"/submit").header("Authorization",first)).andExpect(jsonPath("$.status").value("PENDING"));
        assertEquals(403,pickup(path,first));
        mvc.perform(post(manage+"/decline").header("X-Admin-App-Key",ADMIN_KEY)).andExpect(jsonPath("$.status").value("DECLINED"));
        mvc.perform(post(review+"/submit").header("Authorization",first)).andExpect(status().isOk());
        mvc.perform(post(manage+"/approve").header("X-Admin-App-Key",ADMIN_KEY)).andExpect(jsonPath("$.status").value("APPROVED"));
        assertEquals(200,pickup(path,first));
        mvc.perform(post(manage+"/reset").header("X-Admin-App-Key",ADMIN_KEY)).andExpect(status().isConflict());
        mvc.perform(post(path+"/cancel").header("Authorization",user)).andExpect(status().isOk());
        mvc.perform(post(manage+"/reset").header("X-Admin-App-Key",ADMIN_KEY)).andExpect(jsonPath("$.front").value(false));
    }

    @Test void chatOnlyForParticipantsAndAgreedPrice() throws Exception {
        long id=submit(input()).get("id").asLong();
        var path="/api/v9/order/"+id;
        assertEquals(200,pickup(path,first));
        var chat=path+"/messages";
        String payload="{\"text\":\"Hello\",\"requestId\":\"msg1\"}";
        for (String unauthorized : List.of(stranger,second)) {
            mvc.perform(get(chat).header("Authorization",unauthorized)).andExpect(status().isNotFound());
            mvc.perform(post(chat).header("Authorization",unauthorized).contentType("application/json").content(payload))
                .andExpect(status().isNotFound());
        }
        for (String token : List.of(user,user,first))
            mvc.perform(post(chat).header("Authorization",token).contentType("application/json").content(payload))
                .andExpect(status().isOk());
        assertEquals(1,count(id,"COURIER",firstId,"CHAT"));
        assertEquals(1,count(id,"CUSTOMER",customerId,"CHAT"));
        var history=mvc.perform(get(chat).header("Authorization",user)).andExpect(jsonPath("$.items.length()").value(2))
            .andExpect(jsonPath("$.items[1].senderRole").value("COURIER")).andReturn().getResponse();
        long cursor=json.readTree(history.getContentAsByteArray()).get("items").get(0).get("id").asLong();
        mvc.perform(get(chat+"?afterId="+cursor).header("Authorization",first)).andExpect(jsonPath("$.items.length()").value(1));
        String audit="/api/v9/admin/orders/"+id+"/messages";
        mvc.perform(get(audit).header("Authorization",user)).andExpect(status().is4xxClientError());
        mvc.perform(get(audit).header("X-Admin-App-Key",ADMIN_KEY)).andExpect(jsonPath("$.items.length()").value(2));
        mvc.perform(post(audit).header("X-Admin-App-Key",ADMIN_KEY).contentType("application/json").content(payload))
            .andExpect(status().isMethodNotAllowed());
        assertTrue(alerts.lastChat("CUSTOMER",customerId,id)>0);
        long through=json.readTree(history.getContentAsByteArray()).get("through").asLong();
        assertTrue(through>0);
        mvc.perform(put("/api/v9/push/chats/"+id+"/read?role=CUSTOMER&through="+through)
            .header("Authorization",user)).andExpect(status().isOk());
        assertEquals(0,alerts.lastChat("CUSTOMER",customerId,id));
        assertTrue(alerts.lastChat("COURIER",firstId,id)>0);
        mvc.perform(put("/api/v9/push/inbox/read-all?role=COURIER").header("Authorization",first)).andExpect(status().isOk());
        assertEquals(0,alerts.lastChat("COURIER",firstId,id));
        for(String amount:List.of("0","-1","1.123","null"))
            mvc.perform(put(path).header("Authorization",first).contentType("application/json")
                .content("{\"status\":\"DELIVERED\",\"goodsAmount\":"+amount+"}")).andExpect(status().isConflict());
        mvc.perform(put(path).header("Authorization",first).contentType("application/json")
            .content("{\"status\":\"DELIVERED\",\"goodsAmount\":23.25,\"price\":999}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.price").value(24.25))
            .andExpect(jsonPath("$.blockCode").isEmpty()).andExpect(jsonPath("$.customerPhone").isEmpty());
        assertEquals(1,count(id,"CUSTOMER",customerId,"DELIVERED"));
        mvc.perform(get(chat).header("Authorization",user)).andExpect(jsonPath("$.active").value(false));
        mvc.perform(post(chat).header("Authorization",user).contentType("application/json")
            .content("{\"text\":\"Late\"}")).andExpect(status().isConflict());
        mvc.perform(post(path+"/cancel").header("Authorization",user)).andExpect(status().isConflict());
    }
}
