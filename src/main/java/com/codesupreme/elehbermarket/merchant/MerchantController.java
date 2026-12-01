package com.codesupreme.elehbermarket.merchant;
import com.codesupreme.elehbermarket.dao.product.ProductRepository;
import com.codesupreme.elehbermarket.dao.category.CategoryRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.dao.customer.CustomerRepository;
import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import com.codesupreme.elehbermarket.dto.product.ProductDto;
import com.codesupreme.elehbermarket.dto.order.OrderDto;
import com.codesupreme.elehbermarket.model.product.Product;
import com.codesupreme.elehbermarket.model.order.Order;
import com.codesupreme.elehbermarket.service.impl.order.OrderServiceImpl;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import java.util.*;
@RestController @RequestMapping("/api/v9/merchant") @RequiredArgsConstructor
public class MerchantController {
 private final MerchantAuth auth;
 private final StoreRepository stores;
 private final ProductRepository products;
 private final CategoryRepository categories;
 private final OrderRepository orders;
 private final OrderServiceImpl orderService;
 private final CustomerRepository customers;
 private final CourierRepository couriers;
 private final com.codesupreme.elehbermarket.dao.notification.NotificationRepository notifications;
 public record Credentials(String phone,String password) {}
 public record Registration(String name,String phone,String password,String address) {}
 public record Profile(String name,String address,Boolean open) {}
 public record PasswordChange(String currentPassword,String password) {}
 public record Stage(String status) {}
 @PostMapping("/register") @Transactional
 public MerchantAuth.LoginView register(@RequestBody Registration input) {
  String phone=MerchantAuth.phone(input.phone());
  if(phone.equals("elehbermarket"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Telefon nömrəsi daxil edin.");
  if(stores.findByPhone(phone).isPresent())throw new ResponseStatusException(HttpStatus.CONFLICT,"Bu telefonla mağaza artıq mövcuddur.");
  auth.checkPassword(input.password());MerchantStore s=new MerchantStore();
  s.setName(MerchantAuth.required(input.name(),150,"Mağaza adı"));s.setPhone(phone);s.setAddress(MerchantAuth.required(input.address(),500,"Ünvan"));s.setPasswordHash(MerchantAuth.passwordHash(input.password()));
  return auth.session(stores.save(s));
 }
 @PostMapping("/login") public MerchantAuth.LoginView login(@RequestBody Credentials c){return auth.login(c.phone(),c.password());}
 @PostMapping("/logout") public void logout(@RequestHeader(value="Authorization",required=false) String token){auth.logout(token);}
 @GetMapping("/me") public MerchantAuth.StoreView me(@RequestHeader(value="Authorization",required=false) String token){return auth.view(auth.require(token));}
 @PutMapping("/me") @Transactional public MerchantAuth.StoreView profile(@RequestHeader(value="Authorization",required=false) String token,@RequestBody Profile input){
  MerchantStore s=auth.require(token);s.setName(MerchantAuth.required(input.name(),150,"Mağaza adı"));s.setAddress(MerchantAuth.required(input.address(),500,"Ünvan"));if(input.open()!=null)s.setOpen(input.open());return auth.view(stores.save(s));
 }
 @PutMapping("/password") @Transactional public void password(@RequestHeader(value="Authorization",required=false) String token,@RequestBody PasswordChange input){
  MerchantStore s=auth.require(token);if(!auth.passwordMatches(input.currentPassword(),s))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Cari şifrə yanlışdır.");auth.checkPassword(input.password());s.setPasswordHash(MerchantAuth.passwordHash(input.password()));stores.save(s);
 }
 @GetMapping("/products") public List<ProductDto> products(@RequestHeader(value="Authorization",required=false) String token){return products.findByStoreId(auth.require(token).getId()).stream().map(CatalogMapping::dto).toList();}
 private Product ownedProduct(Long id,Long storeId){return products.findById(id).filter(p->storeId.equals(p.getStoreId())).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Məhsul tapılmadı."));}
 private void fill(Product p,ProductDto input) {
  p.setName(MerchantAuth.required(input.getName(),200,"Məhsul adı"));
  if(input.getPrice()==null || !Double.isFinite(input.getPrice()) || input.getPrice()<0.01 || input.getPrice()>999999 || Math.abs(input.getPrice()*100-Math.round(input.getPrice()*100))>0.00001)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Qiymət ən çox iki qəpik rəqəmi ilə 0.01–999999 ₼ olmalıdır.");
  p.setPrice(input.getPrice());p.setUnit(MerchantAuth.required(input.getUnit(),100,"Ölçü vahidi"));
  String category=MerchantAuth.required(input.getCategory(),255,"Kateqoriya");
  if(categories.findAll().stream().noneMatch(c->category.equals(c.getName())))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Kateqoriya tapılmadı.");p.setCategory(category);
  String image=input.getImageUrl()==null?"":input.getImageUrl().trim();
  if(image.length()>255 || (!image.isEmpty() && !image.startsWith("https://")))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Şəkil HTTPS ünvanı olmalıdır (ən çox 255 simvol).");
  p.setImageUrl(image);p.setAvailable(!Boolean.FALSE.equals(input.getAvailable()));p.setArchived(Boolean.TRUE.equals(input.getArchived()));
 }
 @PostMapping("/products") @Transactional public ProductDto create(@RequestHeader(value="Authorization",required=false) String token,@RequestBody ProductDto input){
  MerchantStore s=auth.require(token);Product p=new Product();p.setStoreId(s.getId());p.setStore(s);fill(p,input);return CatalogMapping.dto(products.save(p));
 }
 @PutMapping("/products/{id}") @Transactional public ProductDto update(@RequestHeader(value="Authorization",required=false) String token,@PathVariable Long id,@RequestBody ProductDto input){
  Product p=ownedProduct(id,auth.require(token).getId());fill(p,input);return CatalogMapping.dto(products.save(p));
 }
 @DeleteMapping("/products/{id}") @Transactional public void archive(@RequestHeader(value="Authorization",required=false) String token,@PathVariable Long id){Product p=ownedProduct(id,auth.require(token).getId());p.setArchived(true);products.save(p);}
 @GetMapping("/orders") @Transactional(readOnly=true) public List<OrderDto> orders(@RequestHeader(value="Authorization",required=false) String token){return orders.findByStoreId(auth.require(token).getId()).stream().sorted(Comparator.comparing(Order::getId).reversed()).map(orderService::dto).toList();}
 private Order ownedOrder(Long id,Long storeId){return orders.lockById(id).filter(o->storeId.equals(o.getStoreId())).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Sifariş tapılmadı."));}
 @GetMapping("/orders/{id}") @Transactional public Map<String,Object> detail(@RequestHeader(value="Authorization",required=false) String token,@PathVariable Long id){
  Order o=ownedOrder(id,auth.require(token).getId());Map<String,Object> result=new HashMap<>();result.put("order",orderService.dto(o));
  if(o.getCustomerId()!=null)customers.findById(o.getCustomerId()).ifPresent(c->result.put("customer",Map.of("fullName",Objects.toString(c.getFullName(),""),"phone",Objects.toString(c.getPhone(),""))));
  if(o.getCourierId()!=null)couriers.findById(o.getCourierId()).ifPresent(c->result.put("courier",Map.of("fullName",Objects.toString(c.getFullName(),""),"phone",Objects.toString(c.getPhone(),""))));return result;
 }
 @PutMapping("/orders/{id}/preparation") @Transactional public OrderDto stage(@RequestHeader(value="Authorization",required=false) String token,@PathVariable Long id,@RequestBody Stage input){
  Order o=ownedOrder(id,auth.require(token).getId());
  if(!"CONFIRMED".equals(o.getStatus()) || o.getCourierId()!=null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Sifariş artıq dəyişib.");
  String current=o.getPreparationStatus();String next=input.status();
  if("CANCELLED".equals(next)){o.setStatus("CANCELLED");}
  else if(("NEW".equals(current) && "PREPARING".equals(next)) || ("PREPARING".equals(current) && "READY".equals(next)))o.setPreparationStatus(next);
  else throw new ResponseStatusException(HttpStatus.CONFLICT,"Sifarişin hazırlanma mərhələsi dəyişib.");
  orders.save(o);
  String text="CANCELLED".equals(next)?"Mağaza sifarişinizi ləğv etdi.":"READY".equals(next)?"Sifarişiniz hazırdır, kuryer gözlənilir.":"Mağaza sifarişinizi hazırlayır.";
  notifications.save(com.codesupreme.elehbermarket.model.notification.Notification.builder().customerId(o.getCustomerId()).title("Sifariş #"+o.getId()).message(text).date(java.time.Instant.now().toString()).build());
  return orderService.dto(o);
 }
}
