package com.codesupreme.elehbermarket.push;
import com.codesupreme.elehbermarket.model.order.Order;
import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import com.codesupreme.elehbermarket.dao.notification.NotificationRepository;
import com.codesupreme.elehbermarket.model.notification.Notification;
import org.springframework.stereotype.Service;
import java.time.Instant;
@Service @lombok.RequiredArgsConstructor
public class OrderAlerts {
 private final MarketAlertRepository alerts;private final CourierRepository couriers;private final NotificationRepository legacy;
 private void add(String role,Long owner,Order o,String event,String message){
  if(owner==null)return;Instant now=Instant.now();var a=new MarketAlert();a.setRole(role);a.setOwnerId(owner);a.setOrderId(o.getId());a.setEvent(event);a.setTitle("Sifariş #"+o.getId());a.setMessage(message);a.setCreatedAt(now);a.setNextAttemptAt(now);
  if("CUSTOMER".equals(role)){var n=legacy.save(Notification.builder().customerId(owner).title(a.getTitle()).message(message).date(now.toString()).build());a.setLegacyNotificationId(n.getId());}
  alerts.save(a);
 }
 public void created(Order o){add("CUSTOMER",o.getCustomerId(),o,"CREATED","Sifarişiniz qəbul edildi.");add("MERCHANT",o.getStoreId(),o,"CREATED","Yeni sifariş daxil oldu. Hazırlamağa başlayın.");add("ADMIN",0L,o,"CREATED","Yeni sifariş yaradıldı.");}
 public void stage(Order o,String stage){
  String text=switch(stage){case "CANCELLED"->"Sifariş ləğv edildi.";case "PREPARING"->"Mağaza sifarişinizi hazırlayır.";case "READY"->"Sifarişiniz hazırdır, kuryer gözlənilir.";case "DELIVERING"->"Kuryer sifarişinizi götürdü və yola çıxdı.";case "DELIVERED"->"Sifarişiniz çatdırıldı.";default->throw new IllegalArgumentException(stage);};
  add("CUSTOMER",o.getCustomerId(),o,stage,text);add("ADMIN",0L,o,stage,text);
  if(!"PREPARING".equals(stage)&&!"READY".equals(stage))add("MERCHANT",o.getStoreId(),o,stage,text);
  if("READY".equals(stage))couriers.findAll().stream().filter(c->!Boolean.TRUE.equals(c.getIsDisable())).forEach(c->add("COURIER",c.getId(),o,stage,"Yeni hazır sifariş var. Çatdırılma üçün götürə bilərsiniz."));
  if("DELIVERING".equals(stage)||"DELIVERED".equals(stage))add("COURIER",o.getCourierId(),o,stage,"DELIVERING".equals(stage)?"Sifariş sizə təyin edildi.":"Çatdırılma tamamlandı.");
 }
}
