package com.codesupreme.elehbermarket.push;
import com.codesupreme.elehbermarket.merchant.*;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.dao.customer.CustomerRepository;
import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.Instant;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class PushDispatcherTest {
 MarketAlertRepository alerts=mock(MarketAlertRepository.class);PushDeviceRepository devices=mock(PushDeviceRepository.class);FcmGateway gateway=mock(FcmGateway.class);PushReceiptRepository receipts=mock(PushReceiptRepository.class);
 PushDispatcher worker=new PushDispatcher(receipts,mock(OrderRepository.class),alerts,devices,gateway,mock(AppSessionRepository.class),mock(SessionRepository.class),mock(CustomerRepository.class),mock(CourierRepository.class),mock(StoreRepository.class));
 MarketAlert alert(){var a=new MarketAlert();a.setId(1L);a.setRole("ADMIN");a.setOwnerId(0L);a.setEvent("CREATED");a.setCreatedAt(Instant.now().minusSeconds(10));return a;}
 PushDevice device(String token){var d=new PushDevice();d.setTokenHash(token);d.setRole("ADMIN");d.setOwnerId(0L);d.setSessionHash("key");d.setUpdatedAt(Instant.now().minusSeconds(30));return d;}
 @Test void retriesDoNotSendAgainToSuccessfulDevices(){
  ReflectionTestUtils.setField(worker,"adminHash","key");when(gateway.enabled()).thenReturn(true);var a=alert();var one=device("one");var two=device("two");when(alerts.findTop50ByDispatchedFalseAndNextAttemptAtBeforeOrderByIdAsc(any())).thenReturn(List.of(a));when(devices.findByRoleAndOwnerId("ADMIN",0L)).thenReturn(List.of(one,two));Set<String> saved=new HashSet<>();when(receipts.existsById(any())).thenAnswer(i->saved.contains(i.getArgument(0)));when(receipts.save(any())).thenAnswer(i->{PushReceipt r=i.getArgument(0);saved.add(r.getId());return r;});
  when(gateway.send(one,a)).thenReturn(FcmGateway.Result.SENT);when(gateway.send(two,a)).thenReturn(FcmGateway.Result.RETRY,FcmGateway.Result.SENT);worker.dispatch();assertFalse(a.isDispatched());worker.dispatch();assertTrue(a.isDispatched());verify(gateway,times(1)).send(one,a);verify(gateway,times(2)).send(two,a);
 }
 @Test void revokedCredentialsAndUnregisteredTokensAreRemoved(){
  ReflectionTestUtils.setField(worker,"adminHash","key");when(gateway.enabled()).thenReturn(true);var a=alert();var old=device("old");old.setSessionHash("revoked");var invalid=device("invalid");when(alerts.findTop50ByDispatchedFalseAndNextAttemptAtBeforeOrderByIdAsc(any())).thenReturn(List.of(a));when(devices.findByRoleAndOwnerId("ADMIN",0L)).thenReturn(List.of(old,invalid));when(gateway.send(invalid,a)).thenReturn(FcmGateway.Result.INVALID);worker.dispatch();verify(devices).delete(old);verify(devices).delete(invalid);verify(gateway,never()).send(old,a);assertTrue(a.isDispatched());
 }
}
