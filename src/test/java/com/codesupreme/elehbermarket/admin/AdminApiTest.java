package com.codesupreme.elehbermarket.admin;
import com.codesupreme.elehbermarket.merchant.*;
import com.codesupreme.elehbermarket.dao.category.CategoryRepository;
import com.codesupreme.elehbermarket.dao.product.ProductRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.dao.customer.CustomerRepository;
import com.codesupreme.elehbermarket.model.category.Category;
import com.codesupreme.elehbermarket.model.product.Product;
import com.codesupreme.elehbermarket.model.customer.Customer;
import com.codesupreme.elehbermarket.model.order.Order;
import com.codesupreme.elehbermarket.model.order.ProductItem;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(properties={"market.merchant-enabled=true","market.admin-app-key-hash=85d8c962078bf22408ecc06ab2d6fe386ed450a5bb9548d400b4adec53974970","server.ssl.enabled=false","spring.datasource.url=jdbc:h2:mem:admin;DB_CLOSE_DELAY=-1","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc @Transactional
class AdminApiTest {
 @Autowired com.codesupreme.elehbermarket.dao.courier.CourierRepository couriers;
 @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired StoreRepository stores;@Autowired ProductRepository products;@Autowired CategoryRepository categories;@Autowired OrderRepository orders;@Autowired CustomerRepository customers;@Autowired AppAuth appAuth;
 String token="direct-admin-application-key-1234567890";MerchantStore shop;Category category;
 @BeforeEach void setup()throws Exception{
  shop=new MerchantStore();shop.setName("Test store");shop.setPhone("994501234567");shop.setAddress("Baku");shop.setPasswordHash(MerchantAuth.passwordHash("ShopPassword123"));shop=stores.saveAndFlush(shop);
  category=categories.saveAndFlush(Category.builder().name("Milk").imageUrl("").build());
 }
 @Test void panelWorksWithoutAnyLoginOrSession()throws Exception{
  mvc.perform(get("/api/v9/admin/stores").header("X-Admin-App-Key",token)).andExpect(status().isOk());
  for(String path:List.of("login","app-session","logout","password"))mvc.perform(post("/api/v9/admin/"+path).contentType("application/json").content("{}")).andExpect(status().isNotFound());
 }
 @Test void matrixParametersCannotBypassPrivateRoutes()throws Exception{
  mvc.perform(get("/api/v9/admin;matrix=yes/stores")).andExpect(status().isForbidden());
  mvc.perform(get("/api/v9/customer;matrix=yes")).andExpect(status().isUnauthorized());
  mvc.perform(post("/api/v9/category;matrix=yes").contentType("application/json").content("{\"name\":\"Forbidden\"}")).andExpect(status().isForbidden());
 }
 @Test void privateEndpointsRequireAdmin()throws Exception{
  for(String path:List.of("dashboard","stores","products","categories","customers","couriers","orders"))mvc.perform(get("/api/v9/admin/"+path)).andExpect(status().isForbidden());
  Customer c=customers.saveAndFlush(Customer.builder().fullName("Test").phone("0001").password("secret").isDisable(false).build());String customer=appAuth.issue("CUSTOMER",c.getId());mvc.perform(get("/api/v9/admin/stores").header("Authorization","Bearer "+customer)).andExpect(status().isForbidden());
 }
 @Test void adminCatalogWriteAndCategoryRenamePropagate()throws Exception{
  String body=json.writeValueAsString(Map.of("storeId",shop.getId(),"name","Milk bottle","price",2.5,"unit","1 L","category","Milk","imageUrl",""));
  String response=mvc.perform(post("/api/v9/admin/products").header("X-Admin-App-Key",token).contentType("application/json").content(body)).andExpect(status().isOk()).andExpect(jsonPath("$.storeId").value(shop.getId())).andReturn().getResponse().getContentAsString();long id=json.readTree(response).get("id").asLong();
  mvc.perform(put("/api/v9/admin/categories/"+category.getId()).header("X-Admin-App-Key",token).contentType("application/json").content("{\"name\":\"Dairy\",\"imageUrl\":\"\"}")).andExpect(status().isOk());assertEquals("Dairy",products.findById(id).orElseThrow().getCategory());
  mvc.perform(delete("/api/v9/admin/categories/"+category.getId()).header("X-Admin-App-Key",token)).andExpect(status().isConflict());
 }
 @Test void blockedShopCannotLoginOrAppearInCatalog()throws Exception{
  products.saveAndFlush(Product.builder().name("Milk").price(2.5).unit("1 L").category("Milk").storeId(shop.getId()).store(shop).available(true).archived(false).build());
  mvc.perform(put("/api/v9/admin/stores/"+shop.getId()).header("X-Admin-App-Key",token).contentType("application/json").content("{\"disabled\":true}")).andExpect(status().isOk());
  mvc.perform(post("/api/v9/merchant/login").contentType("application/json").content("{\"phone\":\"0501234567\",\"password\":\"ShopPassword123\"}")).andExpect(status().isUnauthorized());mvc.perform(get("/api/v9/product")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
 }
 @Test void passwordIsNeverReturnedAndBlankEditPreservesIt()throws Exception{
  Customer c=customers.saveAndFlush(Customer.builder().fullName("Customer").phone("0001").password("PrivatePassword").isDisable(false).build());
  mvc.perform(get("/api/v9/admin/customers").header("X-Admin-App-Key",token)).andExpect(status().isOk()).andExpect(jsonPath("$[0].password").doesNotExist());
  mvc.perform(put("/api/v9/admin/customers/"+c.getId()).header("X-Admin-App-Key",token).contentType("application/json").content("{\"fullName\":\"Updated\",\"password\":\"\"}")).andExpect(status().isOk());assertEquals("PrivatePassword",customers.findById(c.getId()).orElseThrow().getPassword());
 }
 @Test void productOwnerCannotBeChangedByEditing()throws Exception{
  Product p=products.saveAndFlush(Product.builder().name("Milk").price(2.5).unit("1 L").category("Milk").storeId(shop.getId()).store(shop).available(true).archived(false).build());
  mvc.perform(put("/api/v9/admin/products/"+p.getId()).header("X-Admin-App-Key",token).contentType("application/json").content("{\"storeId\":999,\"name\":\"Milk\",\"price\":2.5,\"unit\":\"1 L\",\"category\":\"Milk\"}")).andExpect(status().isConflict());
 }
 @Test void activeOrderCannotBeDeletedUntilCancelled()throws Exception{
  Customer c=customers.saveAndFlush(Customer.builder().fullName("Test").isDisable(false).build());
  Order o=orders.saveAndFlush(Order.builder().storeId(shop.getId()).customerId(c.getId()).status("CONFIRMED").preparationStatus("NEW").price(3.5).address("Test").products(new ArrayList<>()).build());
  mvc.perform(delete("/api/v9/admin/orders/"+o.getId()).header("X-Admin-App-Key",token)).andExpect(status().isConflict());mvc.perform(put("/api/v9/admin/orders/"+o.getId()+"/cancel").header("X-Admin-App-Key",token)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));mvc.perform(delete("/api/v9/admin/orders/"+o.getId()).header("X-Admin-App-Key",token)).andExpect(status().isOk());
 }
 @Test void resettingCustomerPasswordRevokesTheirSession()throws Exception{
  Customer c=customers.saveAndFlush(Customer.builder().fullName("Test").password("PreviousPassword").isDisable(false).build());String userToken=appAuth.issue("CUSTOMER",c.getId());
  mvc.perform(put("/api/v9/admin/customers/"+c.getId()).header("X-Admin-App-Key",token).contentType("application/json").content("{\"password\":\"NewPassword123\"}")).andExpect(status().isOk());mvc.perform(get("/api/v9/order").header("Authorization","Bearer "+userToken)).andExpect(status().isUnauthorized());
 }
 @Test void courierPasswordIsAvailableOnlyFromProtectedAdminAction()throws Exception{
  var c=couriers.saveAndFlush(com.codesupreme.elehbermarket.model.courier.Courier.builder().fullName("Test courier").phone("0009").password("TestCourier123").isDisable(false).isRequest(false).build());
  String path="/api/v9/admin/couriers/"+c.getId()+"/password";
  mvc.perform(get(path)).andExpect(status().isForbidden());
  mvc.perform(get(path).header("X-Admin-App-Key",token)).andExpect(status().isOk()).andExpect(jsonPath("$.password").value("TestCourier123"));
  mvc.perform(get("/api/v9/admin/couriers/"+c.getId()).header("X-Admin-App-Key",token)).andExpect(status().isOk()).andExpect(jsonPath("$.password").doesNotExist());
 }

 @Test void customerPasswordIsAvailableOnlyFromProtectedAdminAction()throws Exception{
  var c=customers.saveAndFlush(Customer.builder().fullName("Test customer").phone("0008").password("TestCustomer123").isDisable(false).build());
  String path="/api/v9/admin/customers/"+c.getId()+"/password";
  mvc.perform(get(path)).andExpect(status().isForbidden());
  String customerToken=appAuth.issue("CUSTOMER",c.getId());
  mvc.perform(get(path).header("Authorization","Bearer "+customerToken)).andExpect(status().isForbidden());
  mvc.perform(get(path).header("X-Admin-App-Key",token)).andExpect(status().isOk()).andExpect(jsonPath("$.password").value("TestCustomer123"));
  mvc.perform(get("/api/v9/admin/customers/"+c.getId()).header("X-Admin-App-Key",token)).andExpect(status().isOk()).andExpect(jsonPath("$.password").doesNotExist());
 }

}
