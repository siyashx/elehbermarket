package com.codesupreme.elehbermarket.service.impl.order;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.dao.product.ProductRepository;
import com.codesupreme.elehbermarket.dto.order.*;
import com.codesupreme.elehbermarket.dto.product.ProductDto;
import com.codesupreme.elehbermarket.model.order.*;
import com.codesupreme.elehbermarket.model.product.Product;
import com.codesupreme.elehbermarket.merchant.*;
import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import com.codesupreme.elehbermarket.dao.customer.CustomerRepository;
import com.codesupreme.elehbermarket.service.inter.order.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.*;
@Service @RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {
 private final com.codesupreme.elehbermarket.push.OrderAlerts alerts;
 private final OrderRepository orders;
 private final ProductRepository products;
 private final StoreRepository stores;
 private final CourierRepository couriers;
 private final CustomerRepository customers;
 private static ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}
 public OrderDto dto(Order o) {
  if (o.shopping()) return shoppingDto(o);
  List<ProductItemDto> items=o.getProducts().stream().map(i->{
   ProductDto p;
   if(i.getSnapshotName()!=null) p=ProductDto.builder().id(i.getProductId()).name(i.getSnapshotName()).price(i.getSnapshotPrice()).unit(i.getSnapshotUnit()).imageUrl(i.getSnapshotImageUrl()).category(i.getSnapshotCategory()).storeId(o.getStoreId()).build();
   else p=products.findById(i.getProductId()).map(CatalogMapping::dto).orElse(ProductDto.builder().id(i.getProductId()).name("Silinmiş məhsul").price(0.0).build());
   return ProductItemDto.builder().productId(i.getProductId()).quantity(i.getQuantity()).product(p).build();}).toList();
  MerchantStore s=o.getStoreId()==null?null:stores.findById(o.getStoreId()).orElse(null);
  return OrderDto.builder().id(o.getId()).customerId(o.getCustomerId()).courierId(o.getCourierId()).products(items).date(o.getDate()).address(o.getAddress()).status(o.getStatus()).price(o.getPrice()).description(o.getDescription()).isDisable(o.getIsDisable()).createdAt(o.getCreatedAt())
   .storeId(o.getStoreId()).storeName(s==null?"Ələhbər Market":s.getName()).storeAddress(s==null?"":s.getAddress()).storePhone(s==null || !Objects.toString(s.getPhone(),"").matches("[0-9+ ]+")?"":s.getPhone()).preparationStatus(o.getPreparationStatus()).build();
 }
 private OrderDto shoppingDto(Order order) {
  var result = OrderDto.builder()
      .id(order.getId()).orderType(order.getOrderType()).products(List.of())
      .customerId(order.getCustomerId()).courierId(order.getCourierId())
      .description(order.getDescription()).price(order.getPrice()).goodsAmount(order.getGoodsAmount())
      .courierNote(order.getCourierNote()).cancelCode(order.getCancelCode()).hasReceipt(order.getReceiptRef()!=null)
      .deliveryFee(1).address(order.getAddress()).building(order.getBuilding())
      .block(order.getBlock()).floor(order.getFloor()).blockCode(order.getBlockCode())
      .date(order.getDate()).createdAt(order.getCreatedAt()).expiresAt(order.getExpiresAt())
      .status(order.getStatus()).preparationStatus(order.getPreparationStatus())
      .cancelReason(order.getCancelReason()).isDisable(false).build();
  if ("DELIVERING".equals(order.getStatus()) && order.getCourierId()!=null) {
   couriers.findById(order.getCourierId()).ifPresent(c -> {
    result.setCourierPhone(c.getPhone()); result.setCourierName(c.getFullName());
   });
   customers.findById(order.getCustomerId()).ifPresent(c -> {
    result.setCustomerPhone(c.getPhone()); result.setCustomerName(c.getFullName());
   });
  }
  return result;
 }

 @Transactional public OrderDto createOrder(OrderDto input) {
  if(input.getCustomerId()==null || customers.findById(input.getCustomerId()).filter(c->!Boolean.TRUE.equals(c.getIsDisable())).isEmpty())throw bad("Müştəri tapılmadı.");
  if(input.getProducts()==null || input.getProducts().isEmpty() || input.getProducts().size()>200)throw bad("Səbət boşdur və ya çox böyükdür.");
  List<ProductItem> lines=new ArrayList<>();Long storeId=null;BigDecimal subtotal=BigDecimal.ZERO;Set<Long> ids=new HashSet<>();
  for(ProductItemDto line:input.getProducts()) {
   if(line.getProductId()==null || !ids.add(line.getProductId()) || line.getQuantity()==null || line.getQuantity()<1 || line.getQuantity()>999)throw bad("Məhsul miqdarı düzgün deyil.");
   Product p=products.findById(line.getProductId()).orElseThrow(()->bad("Məhsul artıq mövcud deyil."));
   if(storeId!=null && !storeId.equals(p.getStoreId()))throw bad("Bir sifarişdə yalnız bir mağazanın məhsulları ola bilər.");
   if(p.getStoreId()!=null && stores.lockById(p.getStoreId()).isEmpty())throw bad("Mağaza artıq mövcud deyil.");
   if(Boolean.TRUE.equals(p.getArchived()) || Boolean.FALSE.equals(p.getAvailable()) || p.getStore()==null || (!p.getStore().isOpen() || p.getStore().isDisabled()))throw bad("Məhsul hazırda satışda deyil: "+p.getName());
   if(storeId==null)storeId=p.getStoreId();else if(!storeId.equals(p.getStoreId()))throw bad("Bir sifarişdə yalnız bir mağazanın məhsulları ola bilər.");
   subtotal=subtotal.add(BigDecimal.valueOf(p.getPrice()).multiply(BigDecimal.valueOf(line.getQuantity())));
   lines.add(ProductItem.builder().productId(p.getId()).quantity(line.getQuantity()).snapshotName(p.getName()).snapshotPrice(p.getPrice()).snapshotUnit(p.getUnit()).snapshotImageUrl(p.getImageUrl()).snapshotCategory(p.getCategory()).build());
  }
  if(subtotal.compareTo(BigDecimal.ONE)<0)throw bad("Minimum sifariş 1 ₼ olmalıdır.");
  double fee=subtotal.compareTo(BigDecimal.valueOf(15))<0?1:2;
  double total=subtotal.add(BigDecimal.valueOf(fee)).doubleValue();
  if(input.getPrice()==null || Math.abs(input.getPrice()-total)>0.009)throw bad("Məhsul qiyməti dəyişib. Səbəti yeniləyin.");
  Order o=Order.builder().customerId(input.getCustomerId()).products(lines).date(java.time.Instant.now().toString()).address(MerchantAuth.required(input.getAddress(),2000,"Ünvan")).status("CONFIRMED").price(total).description(input.getDescription()==null?"":input.getDescription().substring(0,Math.min(255,input.getDescription().length()))).isDisable(false).storeId(storeId).preparationStatus("NEW").build();
  orders.save(o);alerts.created(o);return dto(o);
 }
 @Transactional(readOnly=true) public OrderDto getOrderById(Long id){return dto(orders.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND)));}
 @Transactional(readOnly=true) public List<OrderDto> getAllOrders(){return orders.findAll().stream().map(this::dto).toList();}
 @Transactional public OrderDto updateOrder(Long id,OrderDto input) {
  String status=input.getStatus();Long courier=input.getCourierId();
  // Use the same lock order as account deletion so a removed account cannot claim a delivery.
  if(courier==null || couriers.lockById(courier).filter(c->c.approved() && !Boolean.TRUE.equals(c.getIsDisable())).isEmpty())throw bad("Kuryer tapılmadı.");
  Order o=orders.lockById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  if ("DELIVERING".equals(status) && o.available(java.time.Instant.now()) && !o.getDeclinedBy().contains(courier)) {
   // Catalogue-era clients submit the entire product snapshot and cannot enter a shopping total.
   if (o.shopping() && input.getProducts()!=null) {
    throw new ResponseStatusException(HttpStatus.GONE, "Bu sifarişi götürmək üçün kuryer tətbiqini yeniləyin.");
   }
   o.setCourierId(courier);
   o.setStatus(status);
  } else if ("DELIVERED".equals(status) && "DELIVERING".equals(o.getStatus()) && courier.equals(o.getCourierId())) {
   if (o.shopping()) {
    var goods = input.getGoodsAmount();
    if (goods == null || goods.signum() <= 0 || goods.precision() - (long)goods.scale() > 16 || goods.stripTrailingZeros().scale() > 2)
     throw bad("Məhsul qiyməti müsbət olmalıdır. Ən çox iki qəpik rəqəmi daxil edin.");
    o.setGoodsAmount(goods);
    o.setPrice(goods.add(BigDecimal.ONE).doubleValue());
   }
   o.setStatus(status);
  }
  else throw bad("Sifarişin vəziyyəti dəyişib və ya sifariş hazır deyil.");
  orders.save(o);alerts.stage(o,status);return dto(o);
 }
 public void deleteOrder(Long id){throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Sifarişi silmək olmaz.");}
}
