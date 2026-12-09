package com.codesupreme.elehbermarket.merchant;

import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.dao.product.ProductRepository;
import com.codesupreme.elehbermarket.push.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service @RequiredArgsConstructor
public class MerchantAccountDeletion {
 private final StoreRepository stores;
 private final ProductRepository products;
 private final OrderRepository orders;
 private final SessionRepository sessions;
 private final PushDeviceRepository devices;
 private final MarketAlertRepository alerts;
 private final PushReceiptRepository receipts;
 private final OrderAlerts orderAlerts;

 @Transactional public void delete(Long id) {
  var store=stores.lockById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  var history=orders.findByStoreId(id).stream().map(o->orders.lockById(o.getId()).orElseThrow()).toList();
  if(history.stream().anyMatch(o->"DELIVERING".equals(o.getStatus())))
   throw new ResponseStatusException(HttpStatus.CONFLICT,"Hesabı silməzdən əvvəl yolda olan çatdırılmanın tamamlanmasını gözləyin.");
  for(var o:history){
   if("CONFIRMED".equals(o.getStatus())){o.setStatus("CANCELLED");orderAlerts.stage(o,"CANCELLED");}
   // Keep transaction snapshots, with no link to the deleted merchant profile.
   o.setStoreId(null);
  }
  orders.saveAll(history);
  var inbox=alerts.findByRoleAndOwnerId("MERCHANT",id);
  inbox.forEach(a->receipts.deleteByIdStartingWith(a.getId()+":"));
  alerts.deleteAll(inbox);
  devices.deleteByRoleAndOwnerId("MERCHANT",id);
  sessions.deleteByStoreId(id);
  products.deleteAll(products.findByStoreId(id));
  products.flush();
  stores.delete(store);
 }
}
