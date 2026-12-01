package com.codesupreme.elehbermarket.merchant;
import com.codesupreme.elehbermarket.dao.product.ProductRepository;
import com.codesupreme.elehbermarket.model.product.Product;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import jakarta.persistence.EntityManager;
import static org.junit.jupiter.api.Assertions.*;
@DataJpaTest(properties={"spring.datasource.password=", "spring.datasource.driver-class-name=org.h2.Driver", "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false"})
class SchemaMappingTest {
 @Autowired StoreRepository stores;
 @Autowired ProductRepository products;
 @Autowired EntityManager entityManager;
 @Test void productOwnerColumnAndRelationMapToSameStore(){
  MerchantStore s=new MerchantStore();s.setName("Test");s.setPhone("994501234567");s.setAddress("Baku");s.setPasswordHash("test");stores.saveAndFlush(s);
  Product p=Product.builder().name("Milk").price(2.5).storeId(s.getId()).available(true).archived(false).build();products.saveAndFlush(p);
  entityManager.clear();Product loaded=products.findById(p.getId()).orElseThrow();
  assertEquals(s.getId(),loaded.getStore().getId());assertEquals("Test",loaded.getStore().getName());
 }
}
