package com.codesupreme.elehbermarket.merchant;
import com.codesupreme.elehbermarket.dao.order.*;
import com.codesupreme.elehbermarket.dao.product.*;
import com.codesupreme.elehbermarket.dao.customer.*;
import com.codesupreme.elehbermarket.dao.courier.*;
import com.codesupreme.elehbermarket.dao.category.*;
import com.codesupreme.elehbermarket.dao.notification.*;
import com.codesupreme.elehbermarket.model.product.*;
import com.codesupreme.elehbermarket.model.order.*;
import com.codesupreme.elehbermarket.model.customer.*;
import com.codesupreme.elehbermarket.model.courier.*;
import com.codesupreme.elehbermarket.dto.order.*;
import com.codesupreme.elehbermarket.dto.product.*;
import com.codesupreme.elehbermarket.service.impl.order.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class MarketplaceTest {
 OrderRepository orders=mock(OrderRepository.class);ProductRepository products=mock(ProductRepository.class);
 StoreRepository stores=mock(StoreRepository.class);CustomerRepository customers=mock(CustomerRepository.class);CourierRepository couriers=mock(CourierRepository.class);
 OrderServiceImpl service=new OrderServiceImpl(mock(com.codesupreme.elehbermarket.push.OrderAlerts.class),orders,products,stores,couriers,customers);
 MerchantStore store(long id){MerchantStore s=new MerchantStore();s.setId(id);s.setName("Store "+id);s.setOpen(true);return s;}
 Product product(long id,long storeId,double price){return Product.builder().id(id).storeId(storeId).store(store(storeId)).name("Milk").price(price).unit("1 L").category("Food").available(true).archived(false).build();}
 OrderDto request(){return OrderDto.builder().customerId(1L).address("Baku").price(3.5).products(List.of(ProductItemDto.builder().productId(1L).quantity(1).build())).build();}
 @BeforeEach void setup(){when(customers.findById(1L)).thenReturn(Optional.of(Customer.builder().id(1L).isDisable(false).build()));when(products.findById(1L)).thenReturn(Optional.of(product(1,1,2.5)));when(orders.save(any())).thenAnswer(i->i.getArgument(0));when(stores.findById(1L)).thenReturn(Optional.of(store(1)));when(stores.lockById(anyLong())).thenAnswer(i->Optional.of(store(i.getArgument(0))));}
 @Test void createsSnapshotAndComputesStage(){OrderDto result=service.createOrder(request());assertEquals("NEW",result.getPreparationStatus());assertEquals(1L,result.getStoreId());assertEquals(3.5,result.getPrice());verify(orders).save(argThat(o->o.getProducts().get(0).getSnapshotPrice()==2.5 && "Milk".equals(o.getProducts().get(0).getSnapshotName())));}
 @Test void rejectsMixedStoreCart(){var req=request();req.setProducts(List.of(req.getProducts().get(0),ProductItemDto.builder().productId(2L).quantity(1).build()));when(products.findById(2L)).thenReturn(Optional.of(product(2,2,4)));assertThrows(ResponseStatusException.class,()->service.createOrder(req));verify(orders,never()).save(any());}
 @Test void rejectsChangedOrForgedPrice(){var req=request();req.setPrice(.01);assertThrows(ResponseStatusException.class,()->service.createOrder(req));}
 @Test void rejectsUnavailableProduct(){var p=product(1,1,2.5);p.setAvailable(false);when(products.findById(1L)).thenReturn(Optional.of(p));assertThrows(ResponseStatusException.class,()->service.createOrder(request()));}
 @Test void closedStoreCanBeBrowsedButArchivedProductsAreHidden(){var p=product(1,1,2.5);p.getStore().setOpen(false);var archived=product(2,1,2);archived.setArchived(true);when(products.findAll()).thenReturn(List.of(p,archived));when(products.findById(1L)).thenReturn(Optional.of(p));var catalog=new com.codesupreme.elehbermarket.service.impl.product.ProductServiceImpl(products);assertEquals(1,catalog.getAllProducts().size());assertFalse(catalog.getProductById(1L).getStoreOpen());}
 @Test void rejectsClosedStore(){var p=product(1,1,2.5);p.getStore().setOpen(false);when(products.findById(1L)).thenReturn(Optional.of(p));assertThrows(ResponseStatusException.class,()->service.createOrder(request()));}
 @Test void rejectsNegativeQuantity(){var req=request();req.getProducts().get(0).setQuantity(-1);assertThrows(ResponseStatusException.class,()->service.createOrder(req));}
 @Test void snapshotsSurviveCatalogChanges(){Order o=Order.builder().id(9L).storeId(1L).products(List.of(ProductItem.builder().productId(1L).quantity(1).snapshotName("Old milk").snapshotPrice(2.0).build())).build();assertEquals("Old milk",service.dto(o).getProducts().get(0).getProduct().getName());assertEquals(2.0,service.dto(o).getProducts().get(0).getProduct().getPrice());verifyNoInteractions(products);}
 @Test void courierCannotPickupBeforeReady(){Order o=Order.builder().id(9L).storeId(1L).status("CONFIRMED").preparationStatus("PREPARING").products(List.of()).build();when(orders.lockById(9L)).thenReturn(Optional.of(o));when(couriers.lockById(2L)).thenReturn(Optional.of(Courier.builder().id(2L).isDisable(false).build()));assertThrows(ResponseStatusException.class,()->service.updateOrder(9L,OrderDto.builder().courierId(2L).status("DELIVERING").build()));}
 @Test void courierCannotReassignDelivery(){Order o=Order.builder().id(9L).courierId(3L).status("DELIVERING").products(List.of()).build();when(orders.lockById(9L)).thenReturn(Optional.of(o));when(couriers.lockById(2L)).thenReturn(Optional.of(Courier.builder().id(2L).isDisable(false).build()));assertThrows(ResponseStatusException.class,()->service.updateOrder(9L,OrderDto.builder().courierId(2L).status("DELIVERED").build()));}
 @Test void storeCannotEditAnotherStoresProduct(){MerchantAuth auth=mock(MerchantAuth.class);when(auth.require("token")).thenReturn(store(2));var controller=new MerchantController(auth,mock(MerchantAccountDeletion.class),mock(com.codesupreme.elehbermarket.push.OrderAlerts.class),mock(CatalogEditor.class),stores,products,mock(CategoryRepository.class),orders,service,customers,couriers,mock(NotificationRepository.class));assertThrows(ResponseStatusException.class,()->controller.update("token",1L,ProductDto.builder().name("Hacked").build()));verify(products,never()).save(any());}
 @Test void storeCannotSeeAnotherStoresOrder(){MerchantAuth auth=mock(MerchantAuth.class);when(auth.require("token")).thenReturn(store(2));when(orders.lockById(9L)).thenReturn(Optional.of(Order.builder().id(9L).storeId(1L).build()));var controller=new MerchantController(auth,mock(MerchantAccountDeletion.class),mock(com.codesupreme.elehbermarket.push.OrderAlerts.class),mock(CatalogEditor.class),stores,products,mock(CategoryRepository.class),orders,service,customers,couriers,mock(NotificationRepository.class));assertThrows(ResponseStatusException.class,()->controller.detail("token",9L));}
 @Test void saltedPasswordsAndHashedSessions(){var auth=new MerchantAuth(stores,mock(SessionRepository.class));MerchantStore s=store(1);String hash=MerchantAuth.passwordHash("SomeSecret123");s.setPasswordHash(hash);assertNotEquals(hash,MerchantAuth.passwordHash("SomeSecret123"));assertTrue(auth.passwordMatches("SomeSecret123",s));assertFalse(auth.passwordMatches("Wrong",s));assertEquals(64,MerchantAuth.digest("token").length());}
}
