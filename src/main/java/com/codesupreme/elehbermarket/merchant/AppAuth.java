package com.codesupreme.elehbermarket.merchant;
import com.codesupreme.elehbermarket.dao.customer.CustomerRepository;
import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.dao.notification.NotificationRepository;
import com.codesupreme.elehbermarket.model.order.Order;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.*;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.security.SecureRandom;
import java.util.Base64;
@Service @RequiredArgsConstructor
public class AppAuth {
 private final AppSessionRepository sessions;
 private final CustomerRepository customers;
 private final CourierRepository couriers;
 private final OrderRepository orders;
 private final NotificationRepository notifications;
 public String issue(String role,Long id) {
  byte[] random=new byte[32];new SecureRandom().nextBytes(random);String token=Base64.getUrlEncoder().withoutPadding().encodeToString(random);
  AppSession s=new AppSession();s.setTokenHash(MerchantAuth.digest(token));s.setRole(role);s.setOwnerId(id);s.setExpiresAt(Instant.now().plus(30,ChronoUnit.DAYS));sessions.save(s);return token;
 }
 public AppSession require(String header) {
  if(header==null || !header.startsWith("Bearer "))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Hesabınıza yenidən daxil olun.");
  AppSession s=sessions.findById(MerchantAuth.digest(header.substring(7))).filter(v->v.getExpiresAt().isAfter(Instant.now())).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Sessiya bitib."));
  boolean active="CUSTOMER".equals(s.getRole())?customers.findById(s.getOwnerId()).filter(c->!Boolean.TRUE.equals(c.getIsDisable())).isPresent():"COURIER".equals(s.getRole())&&couriers.findById(s.getOwnerId()).filter(c->!Boolean.TRUE.equals(c.getIsDisable())).isPresent();
  if(!active)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Hesab aktiv deyil.");return s;
 }
 public AppSession current(){return (AppSession)((ServletRequestAttributes)RequestContextHolder.currentRequestAttributes()).getRequest().getAttribute("appSession");}
 public boolean visible(Order o,AppSession s){return "CUSTOMER".equals(s.getRole())?s.getOwnerId().equals(o.getCustomerId()):s.getOwnerId().equals(o.getCourierId()) || o.available(Instant.now());}
 public void logout(HttpServletRequest req){AppSession s=require(req.getHeader("Authorization"));sessions.deleteById(s.getTokenHash());}
 public void check(HttpServletRequest req) {
  String path=org.springframework.web.util.UrlPathHelper.defaultInstance.getLookupPathForRequest(req),method=req.getMethod();
  if(method.equals("OPTIONS"))return;
  boolean account=path.matches("/api/v9/(customer|courier)(/.*)?");
  if(account && method.equals("POST") && (path.matches("/api/v9/(customer|courier)") || path.endsWith("/login")))return;
  if(!account && !path.matches("/api/v9/(order|notification)(/.*)?"))return;
  AppSession s=require(req.getHeader("Authorization"));req.setAttribute("appSession",s);
  boolean customer="CUSTOMER".equals(s.getRole());
  if(path.startsWith("/api/v9/order")) {
   if(!customer && couriers.findById(s.getOwnerId()).filter(c -> c.approved()).isEmpty())
    throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Kuryer hesabının təsdiqi gözlənilir.");
   if(method.equals("POST") && !customer && !path.matches("/api/v9/order/[0-9]+/(cancel|messages|decline|receipt)"))deny();
   if(method.equals("PUT") && customer)deny();
   if(method.equals("DELETE"))deny();
   if(method.equals("GET") && path.matches("/api/v9/order/[0-9]+")){Long id=Long.parseLong(path.substring(path.lastIndexOf('/')+1));if(orders.findById(id).filter(o->visible(o,s)).isEmpty())missing();}
  } else if(path.startsWith("/api/v9/notification")) {
   if(!customer || (!method.equals("GET")&&!method.equals("POST")))deny();
   if(path.matches("/api/v9/notification/[0-9]+")){Long id=Long.parseLong(path.substring(path.lastIndexOf('/')+1));if(notifications.findById(id).filter(n->s.getOwnerId().equals(n.getCustomerId())).isEmpty())missing();}
  } else {
   String kind=path.startsWith("/api/v9/customer")?"CUSTOMER":"COURIER";
   if(!path.matches("/api/v9/(customer|courier)/[0-9]+"))deny();
   Long id=Long.parseLong(path.substring(path.lastIndexOf('/')+1));boolean self=kind.equals(s.getRole())&&s.getOwnerId().equals(id);
   if(method.equals("DELETE") || (!method.equals("GET")&&!self))deny();
   if(method.equals("GET")&&!self){
    if(!customer && couriers.findById(s.getOwnerId()).filter(c -> c.approved()).isEmpty())deny();
    boolean related=orders.findAll().stream().anyMatch(o->visible(o,s) && (!o.shopping() || ("DELIVERING".equals(o.getStatus()) && o.getCourierId()!=null)) && (kind.equals("CUSTOMER")?id.equals(o.getCustomerId()):customer&&id.equals(o.getCourierId())));
    if(!related)missing();
   }
  }
 }
 private void deny(){throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Bu əməliyyata icazə yoxdur.");}
 private void missing(){throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Məlumat tapılmadı.");}
}
