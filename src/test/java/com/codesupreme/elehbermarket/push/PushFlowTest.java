package com.codesupreme.elehbermarket.push;
import com.codesupreme.elehbermarket.merchant.*;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.dao.product.ProductRepository;
import com.codesupreme.elehbermarket.dao.customer.CustomerRepository;
import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import com.codesupreme.elehbermarket.model.customer.Customer;
import com.codesupreme.elehbermarket.model.courier.Courier;
import com.codesupreme.elehbermarket.model.product.Product;
import com.codesupreme.elehbermarket.dto.order.*;
import com.codesupreme.elehbermarket.service.impl.order.OrderServiceImpl;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(properties={"market.merchant-enabled=true","market.admin-app-key-hash=85d8c962078bf22408ecc06ab2d6fe386ed450a5bb9548d400b4adec53974970","server.ssl.enabled=false","spring.datasource.url=jdbc:h2:mem:push;DB_CLOSE_DELAY=-1","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc @Transactional
class PushFlowTest {
 @Autowired MockMvc mvc;@Autowired StoreRepository stores;@Autowired CustomerRepository customers;@Autowired CourierRepository couriers;@Autowired ProductRepository products;
 @Autowired OrderRepository orders;@Autowired AppAuth auth;@Autowired MerchantAuth merchants;@Autowired OrderServiceImpl service;
 @Autowired MarketAlertRepository alerts;@Autowired PushDeviceRepository devices;@Autowired PushDispatcher dispatcher;
 Customer customer,other;Courier courier;MerchantStore shop,second;Product product;String user,foreign,delivery,merchant;
 final String admin="direct-admin-application-key-1234567890",device="test-device-registration-token-1234567890";
 @BeforeEach void setup(){
  customer=customers.saveAndFlush(Customer.builder().fullName("Buyer").isDisable(false).build());other=customers.saveAndFlush(Customer.builder().fullName("Other").isDisable(false).build());
  courier=couriers.saveAndFlush(Courier.builder().fullName("Courier").isDisable(false).build());couriers.saveAndFlush(Courier.builder().fullName("Blocked").isDisable(true).build());
  shop=new MerchantStore();shop.setName("Store A");shop.setPhone("994500001111");shop.setOpen(true);shop=stores.saveAndFlush(shop);
  second=new MerchantStore();second.setName("Store B");second.setPhone("994500002222");second=stores.saveAndFlush(second);
  product=products.saveAndFlush(Product.builder().name("Milk").category("Food").unit("1L").price(2.5).store(shop).storeId(shop.getId()).available(true).archived(false).build());
  user=auth.issue("CUSTOMER",customer.getId());foreign=auth.issue("CUSTOMER",other.getId());delivery=auth.issue("COURIER",courier.getId());merchant=merchants.session(shop).token();
 }
 OrderDto create(){return service.createOrder(OrderDto.builder().customerId(customer.getId()).address("Test").price(3.5).products(List.of(ProductItemDto.builder().productId(product.getId()).quantity(1).build())).build());}
 void device(String token,String auth)throws Exception{mvc.perform(post("/api/v9/push/devices?role=CUSTOMER").header("Authorization","Bearer "+auth).contentType("application/json").content("{\"token\":\""+token+"\",\"platform\":\"android\"}")).andExpect(status().isOk());}
 @Test void registrationCannotChooseAnotherRoleOrOwner()throws Exception{
  mvc.perform(post("/api/v9/push/devices?role=CUSTOMER").contentType("application/json").content("{}")).andExpect(status().isUnauthorized());
  mvc.perform(get("/api/v9/push/inbox?role=COURIER").header("Authorization","Bearer "+user)).andExpect(status().isForbidden());
  mvc.perform(get("/api/v9/push/inbox?role=ADMIN").header("Authorization","Bearer "+user)).andExpect(status().isForbidden());
  device(device,user);var d=devices.findById(MerchantAuth.digest(device)).orElseThrow();assertEquals(customer.getId(),d.getOwnerId());assertEquals("CUSTOMER",d.getRole());
 }
 @Test void rebindIsIdempotentAndLogoutStopsDelivery()throws Exception{
  device(device,user);var date=devices.findById(MerchantAuth.digest(device)).orElseThrow().getUpdatedAt();device(device,user);assertEquals(date,devices.findById(MerchantAuth.digest(device)).orElseThrow().getUpdatedAt());
  device(device,foreign);var d=devices.findById(MerchantAuth.digest(device)).orElseThrow();assertEquals(other.getId(),d.getOwnerId());assertTrue(dispatcher.active(d));
  auth.logout(new org.springframework.mock.web.MockHttpServletRequest(){@Override public String getHeader(String n){return "Authorization".equals(n)?"Bearer "+foreign:null;}});assertFalse(dispatcher.active(d));
 }
 @Test void adminPushOnlySupportsAndroid()throws Exception{
  for(String platform:List.of("android","ios"))mvc.perform(post("/api/v9/push/devices?role=ADMIN").header("X-Admin-App-Key",admin).contentType("application/json").content("{\"token\":\""+device+"\",\"platform\":\""+platform+"\"}")).andExpect(platform.equals("android")?status().isOk():status().isBadRequest());
 }
 @Test void completeOrderLifecycleRoutesOnlyToAppropriateRecipients()throws Exception{
  var o=create();assertEquals(3,alerts.count());assertEquals(0,alerts.countByRoleAndOwnerIdAndReadAtIsNull("MERCHANT",second.getId()));assertEquals(0,alerts.countByRoleAndOwnerIdAndReadAtIsNull("COURIER",courier.getId()));
  for(String stage:List.of("PREPARING","READY"))mvc.perform(put("/api/v9/merchant/orders/"+o.getId()+"/preparation").header("Authorization","Bearer "+merchant).contentType("application/json").content("{\"status\":\""+stage+"\"}")).andExpect(status().isOk());
  assertEquals(1,alerts.countByRoleAndOwnerIdAndReadAtIsNull("COURIER",courier.getId()));
  service.updateOrder(o.getId(),OrderDto.builder().courierId(courier.getId()).status("DELIVERING").build());service.updateOrder(o.getId(),OrderDto.builder().courierId(courier.getId()).status("DELIVERED").build());
  assertEquals(5,alerts.countByRoleAndOwnerIdAndReadAtIsNull("CUSTOMER",customer.getId()));assertEquals(5,alerts.countByRoleAndOwnerIdAndReadAtIsNull("ADMIN",0L));assertEquals(3,alerts.countByRoleAndOwnerIdAndReadAtIsNull("MERCHANT",shop.getId()));
  mvc.perform(get("/api/v9/push/inbox?role=CUSTOMER").header("Authorization","Bearer "+foreign)).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0));
 }
 @Test void inboxReadOwnershipIsEnforced()throws Exception{
  create();var a=alerts.findTop100ByRoleAndOwnerIdOrderByIdDesc("CUSTOMER",customer.getId()).get(0);
  mvc.perform(put("/api/v9/push/inbox/"+a.getId()+"/read?role=CUSTOMER").header("Authorization","Bearer "+foreign)).andExpect(status().isNotFound());
  mvc.perform(put("/api/v9/push/inbox/read-all?role=CUSTOMER").header("Authorization","Bearer "+user)).andExpect(status().isOk());assertEquals(0,alerts.countByRoleAndOwnerIdAndReadAtIsNull("CUSTOMER",customer.getId()));assertEquals(1,alerts.countByRoleAndOwnerIdAndReadAtIsNull("ADMIN",0L));
 }
 @Test void unsuccessfulOrdersDoNotCreateAlerts(){var input=OrderDto.builder().customerId(customer.getId()).address("Test").price(.1).products(List.of(ProductItemDto.builder().productId(product.getId()).quantity(1).build())).build();assertThrows(Exception.class,()->service.createOrder(input));assertEquals(0,alerts.count());}
}
