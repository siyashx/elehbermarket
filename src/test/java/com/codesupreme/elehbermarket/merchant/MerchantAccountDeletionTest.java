package com.codesupreme.elehbermarket.merchant;
import com.codesupreme.elehbermarket.dao.product.ProductRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.model.product.Product;
import com.codesupreme.elehbermarket.model.order.*;
import com.codesupreme.elehbermarket.push.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties={"market.merchant-enabled=true","server.ssl.enabled=false","spring.datasource.url=jdbc:h2:mem:merchant-deletion;DB_CLOSE_DELAY=-1","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc @Transactional
class MerchantAccountDeletionTest {
 @Autowired MockMvc mvc; @Autowired StoreRepository stores; @Autowired ProductRepository products;
 @Autowired OrderRepository orders; @Autowired MerchantAuth auth; @Autowired SessionRepository sessions;
 @Autowired EntityManager em; @Autowired PushDeviceRepository devices;
 MerchantStore store,other; String token;
 @BeforeEach void setup(){store=create("994000000091");other=create("994000000092");token=auth.session(store).token();}
 MerchantStore create(String phone){var s=new MerchantStore();s.setName("Disposable store");s.setPhone(phone);s.setAddress("Personal address");s.setPasswordHash(MerchantAuth.passwordHash("TestPassword123"));return stores.saveAndFlush(s);}
 @Test void deletesOwnAccountProductsSessionsAndCancelsPendingOrders() throws Exception {
  var p=products.saveAndFlush(Product.builder().storeId(store.getId()).store(store).name("Milk").price(2.0).available(true).build());
  var keep=products.saveAndFlush(Product.builder().storeId(other.getId()).store(other).name("Keep").build());
  var o=orders.saveAndFlush(Order.builder().storeId(store.getId()).customerId(123L).status("CONFIRMED").products(new ArrayList<>(List.of(ProductItem.builder().productId(p.getId()).quantity(1).snapshotName("Milk").snapshotPrice(2.0).build()))).price(3.0).build());
  String second=auth.session(store).token();String keepToken=auth.session(other).token();
  mvc.perform(delete("/api/v9/merchant/me").header("Authorization","Bearer "+token)).andExpect(status().isOk());
  em.flush();em.clear();assertFalse(stores.existsById(store.getId()));assertTrue(stores.existsById(other.getId()));
  assertFalse(products.existsById(p.getId()));assertTrue(products.existsById(keep.getId()));
  assertFalse(sessions.existsById(MerchantAuth.digest(token)));assertFalse(sessions.existsById(MerchantAuth.digest(second)));assertTrue(sessions.existsById(MerchantAuth.digest(keepToken)));
  var retained=orders.findById(o.getId()).orElseThrow();assertNull(retained.getStoreId());assertEquals("CANCELLED",retained.getStatus());assertEquals("Milk",retained.getProducts().get(0).getSnapshotName());assertEquals(3.0,retained.getPrice());
  mvc.perform(get("/api/v9/merchant/me").header("Authorization","Bearer "+token)).andExpect(status().isUnauthorized());
  mvc.perform(post("/api/v9/merchant/login").contentType("application/json").content("{\"phone\":\"994000000091\",\"password\":\"TestPassword123\"}")).andExpect(status().isUnauthorized());
  assertTrue(stores.findByPhone("994000000091").isEmpty());
 }
 @Test void cannotDeleteWithoutAuthentication() throws Exception {mvc.perform(delete("/api/v9/merchant/me")).andExpect(status().isUnauthorized());assertTrue(stores.existsById(store.getId()));}
 @Test void refusesDeletionWhileCourierHasAnActiveDelivery() throws Exception {
  orders.saveAndFlush(Order.builder().storeId(store.getId()).status("DELIVERING").products(List.of()).build());
  mvc.perform(delete("/api/v9/merchant/me").header("Authorization","Bearer "+token)).andExpect(status().isConflict());assertTrue(stores.existsById(store.getId()));assertTrue(sessions.existsById(MerchantAuth.digest(token)));
 }
}
