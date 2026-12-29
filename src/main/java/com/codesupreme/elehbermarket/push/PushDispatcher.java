package com.codesupreme.elehbermarket.push;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import com.codesupreme.elehbermarket.merchant.*;
import com.codesupreme.elehbermarket.dao.customer.CustomerRepository;
import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import java.time.Instant;
@Service @EnableScheduling @lombok.RequiredArgsConstructor
public class PushDispatcher {
 private final PushReceiptRepository receipts;
 private final com.codesupreme.elehbermarket.dao.order.OrderRepository orders;
 private final MarketAlertRepository alerts;private final PushDeviceRepository devices;private final FcmGateway gateway;
 private final AppSessionRepository appSessions;private final SessionRepository merchantSessions;private final CustomerRepository customers;private final CourierRepository couriers;private final StoreRepository stores;
 @Value("${market.merchant-enabled:false}") private boolean merchantEnabled;
 @Value("${market.admin-app-key-hash:}") private String adminHash;
 boolean active(PushDevice d){
  if("ADMIN".equals(d.getRole()))return adminHash.equals(d.getSessionHash());
  if("MERCHANT".equals(d.getRole()))return merchantSessions.findById(d.getSessionHash()).filter(s->s.getExpiresAt().isAfter(Instant.now())&&s.getStoreId().equals(d.getOwnerId())).isPresent()&&stores.findById(d.getOwnerId()).filter(s->!s.isDisabled()).isPresent();
  return appSessions.findById(d.getSessionHash()).filter(s->s.getExpiresAt().isAfter(Instant.now())&&s.getRole().equals(d.getRole())&&s.getOwnerId().equals(d.getOwnerId())).isPresent()&&("CUSTOMER".equals(d.getRole())?customers.findById(d.getOwnerId()).filter(c->!Boolean.TRUE.equals(c.getIsDisable())).isPresent():couriers.findById(d.getOwnerId()).filter(c->!Boolean.TRUE.equals(c.getIsDisable())).isPresent());
 }
 @Scheduled(fixedDelayString="${market.push-delay-ms:5000}") @Transactional
 public void dispatch(){
  if(!gateway.enabled())return;
  for(var a:alerts.findTop50ByDispatchedFalseAndNextAttemptAtBeforeOrderByIdAsc(Instant.now())){
   boolean retry=false;
   if(!merchantEnabled && "MERCHANT".equals(a.getRole())){a.setDispatched(true);alerts.save(a);continue;}
   if("COURIER".equals(a.getRole())&&"READY".equals(a.getEvent())&&orders.findById(a.getOrderId()).filter(o->o.available(Instant.now()) && !o.getDeclinedBy().contains(a.getOwnerId())).isEmpty()){a.setDispatched(true);alerts.save(a);continue;}
   if("COURIER".equals(a.getRole()) && "READY".equals(a.getEvent()) && couriers.findById(a.getOwnerId()).filter(c->c.approved()).isEmpty()){a.setDispatched(true);continue;}
   if(a.getCreatedAt().isBefore(Instant.now().minusSeconds(3600))){a.setDispatched(true);alerts.save(a);continue;}
   for(var d:devices.findByRoleAndOwnerId(a.getRole(),a.getOwnerId())){
    if(!active(d)){devices.delete(d);continue;}
    // Devices added after the event must not receive old account/order alerts.
    if(d.getUpdatedAt().isAfter(a.getCreatedAt()))continue;
    String receipt=a.getId()+":"+d.getTokenHash();if(receipts.existsById(receipt))continue;
    var result=gateway.send(d,a);if(result==FcmGateway.Result.SENT)receipts.save(new PushReceipt(receipt));if(result==FcmGateway.Result.INVALID)devices.delete(d);if(result==FcmGateway.Result.RETRY)retry=true;
   }
   a.setAttempts(a.getAttempts()+1);a.setDispatched(!retry||a.getAttempts()>=8);a.setNextAttemptAt(Instant.now().plusSeconds(Math.min(600,15L*(1L<<Math.min(5,a.getAttempts())))));alerts.save(a);
  }
 }
}
