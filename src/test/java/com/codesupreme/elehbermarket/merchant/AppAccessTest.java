package com.codesupreme.elehbermarket.merchant;
import com.codesupreme.elehbermarket.dao.customer.*;
import com.codesupreme.elehbermarket.dao.courier.*;
import com.codesupreme.elehbermarket.dao.order.*;
import com.codesupreme.elehbermarket.dao.notification.*;
import com.codesupreme.elehbermarket.model.customer.Customer;
import com.codesupreme.elehbermarket.model.courier.Courier;
import com.codesupreme.elehbermarket.model.order.Order;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.codesupreme.elehbermarket.dto.customer.CustomerDto;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AppAccessTest {
 AppSessionRepository sessions=mock(AppSessionRepository.class);CustomerRepository customers=mock(CustomerRepository.class);CourierRepository couriers=mock(CourierRepository.class);OrderRepository orders=mock(OrderRepository.class);
 AppAuth auth=new AppAuth(sessions,customers,couriers,orders,mock(NotificationRepository.class));
 AppSession session(String role,long id){AppSession s=new AppSession();s.setTokenHash(MerchantAuth.digest("token"));s.setRole(role);s.setOwnerId(id);s.setExpiresAt(Instant.now().plusSeconds(300));when(sessions.findById(s.getTokenHash())).thenReturn(Optional.of(s));when(customers.findById(id)).thenReturn(Optional.of(Customer.builder().id(id).isDisable(false).build()));when(couriers.findById(id)).thenReturn(Optional.of(Courier.builder().id(id).isDisable(false).build()));return s;}
 MockHttpServletRequest req(String method,String path){var r=new MockHttpServletRequest(method,path);r.addHeader("Authorization","Bearer token");return r;}
 @Test void publicOrderReadsRequireSession(){assertThrows(ResponseStatusException.class,()->auth.check(new MockHttpServletRequest("GET","/api/v9/order")));}
 @Test void customerCannotReadAnotherCustomersOrder(){session("CUSTOMER",1);when(orders.findById(9L)).thenReturn(Optional.of(Order.builder().id(9L).customerId(2L).build()));assertThrows(ResponseStatusException.class,()->auth.check(req("GET","/api/v9/order/9")));}
 @Test void customerCannotWriteCourierStatus(){session("CUSTOMER",1);assertThrows(ResponseStatusException.class,()->auth.check(req("PUT","/api/v9/order/9")));}
 @Test void customerCannotReadFullCustomerDirectory(){session("CUSTOMER",1);assertThrows(ResponseStatusException.class,()->auth.check(req("GET","/api/v9/customer")));}
 @Test void customerCanReadOwnProfile(){session("CUSTOMER",1);assertDoesNotThrow(()->auth.check(req("GET","/api/v9/customer/1")));}
 @Test void courierCanReadReadyOrderContactOnly(){session("COURIER",7);when(orders.findAll()).thenReturn(List.of(Order.builder().id(9L).customerId(2L).status("CONFIRMED").preparationStatus("READY").build()));assertDoesNotThrow(()->auth.check(req("GET","/api/v9/customer/2")));assertThrows(ResponseStatusException.class,()->auth.check(req("GET","/api/v9/customer/3")));}
 @Test void expiredSessionRejected(){var s=session("CUSTOMER",1);s.setExpiresAt(Instant.now().minusSeconds(5));assertThrows(ResponseStatusException.class,()->auth.check(req("GET","/api/v9/order")));}
 @Test void responseDoesNotExposePasswords()throws Exception{var dto=CustomerDto.builder().id(1L).password("private").build();String json=new ObjectMapper().writeValueAsString(dto);assertFalse(json.contains("private"));assertFalse(json.contains("password"));assertEquals("input",new ObjectMapper().readValue("{\"password\":\"input\"}",CustomerDto.class).getPassword());}
}
