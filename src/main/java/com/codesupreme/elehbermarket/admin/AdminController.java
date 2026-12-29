package com.codesupreme.elehbermarket.admin;
import com.codesupreme.elehbermarket.merchant.*;
import com.codesupreme.elehbermarket.dao.product.*;
import com.codesupreme.elehbermarket.dao.category.*;
import com.codesupreme.elehbermarket.dao.order.*;
import com.codesupreme.elehbermarket.dao.customer.*;
import com.codesupreme.elehbermarket.dao.courier.*;
import com.codesupreme.elehbermarket.dao.notification.*;
import com.codesupreme.elehbermarket.model.product.Product;
import com.codesupreme.elehbermarket.model.category.Category;
import com.codesupreme.elehbermarket.model.order.Order;
import com.codesupreme.elehbermarket.model.notification.Notification;
import com.codesupreme.elehbermarket.dto.product.ProductDto;
import com.codesupreme.elehbermarket.dto.order.OrderDto;
import com.codesupreme.elehbermarket.service.impl.order.OrderServiceImpl;
import com.codesupreme.elehbermarket.service.inter.customer.CustomerService;
import com.codesupreme.elehbermarket.service.inter.courier.CourierService;
import com.codesupreme.elehbermarket.dto.customer.CustomerDto;
import com.codesupreme.elehbermarket.dto.courier.CourierDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
@RestController @RequestMapping("/api/v9/admin") @RequiredArgsConstructor
public class AdminController {
 private final AppSessionRepository appSessions;
 private final com.codesupreme.elehbermarket.push.PushDeviceRepository devices;
 private final com.codesupreme.elehbermarket.push.OrderAlerts alerts;
 private final SessionRepository merchantSessions;
 private final StoreRepository stores;
 private final ProductRepository products;
 private final CategoryRepository categories;
 private final OrderRepository orders;
 private final OrderServiceImpl orderService;
 private final CustomerRepository customers;
 private final CourierRepository couriers;
 private final CustomerService customerService;
 private final CourierService courierService;
 private final NotificationRepository notifications;
 private final CatalogEditor editor;
 private final ImageStorage images;
 public record StoreInput(String name,String phone,String address,Boolean open,Boolean disabled,String password) {}
 public record StoreView(Long id,String name,String phone,String address,boolean open,boolean disabled,long productCount,long orderCount) {}
 public record CategoryInput(String name,String imageUrl) {}
 public record AccountInput(String fullName,String address,String password,Boolean isDisable,Boolean isRequest) {}
 private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Məlumat tapılmadı.");}
 private static ResponseStatusException conflict(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}
 @GetMapping("/dashboard") @Transactional(readOnly=true) public Map<String,Object> dashboard(){
  var os=orders.findAll();var rs=couriers.findAll();Map<String,Object> result=new LinkedHashMap<>();
  result.put("waitingOrders",os.stream().filter(o->"CONFIRMED".equals(o.getStatus())).count());
  result.put("deliveringOrders",os.stream().filter(o->"DELIVERING".equals(o.getStatus())).count());
  result.put("cancelledOrders",os.stream().filter(o->"CANCELLED".equals(o.getStatus())).count());
  result.put("customers",customers.count());result.put("couriers",rs.size());result.put("orders",os.size());
  result.put("activeOrders",os.stream().filter(o->List.of("CONFIRMED","DELIVERING").contains(o.getStatus())).count());result.put("deliveredOrders",os.stream().filter(o->"DELIVERED".equals(o.getStatus())).count());result.put("courierRequests",rs.stream().filter(c->Boolean.TRUE.equals(c.getIsRequest())).count());return result;
 }
 private StoreView storeView(MerchantStore s){return new StoreView(s.getId(),s.getName(),s.getPhone(),s.getAddress(),s.isOpen(),s.isDisabled(),products.findByStoreId(s.getId()).stream().filter(p->!Boolean.TRUE.equals(p.getArchived())).count(),orders.findByStoreId(s.getId()).size());}
 @GetMapping("/stores") @Transactional(readOnly=true) public List<StoreView> stores(){return stores.findAll().stream().map(this::storeView).toList();}
 @GetMapping("/stores/{id}") @Transactional(readOnly=true) public StoreView store(@PathVariable Long id){return storeView(stores.findById(id).orElseThrow(AdminController::missing));}
 private void fillStore(MerchantStore s,StoreInput input,boolean creating){
  if(creating||input.name()!=null)s.setName(MerchantAuth.required(input.name(),150,"Mağaza adı"));
  if(creating||input.phone()!=null){String phone=MerchantAuth.phone(input.phone());if(stores.findByPhone(phone).filter(other->!Objects.equals(other.getId(),s.getId())).isPresent())throw conflict("Bu giriş nömrəsi artıq istifadə olunur.");s.setPhone(phone);}
  if(creating||input.address()!=null)s.setAddress(MerchantAuth.required(input.address(),500,"Mağaza ünvanı"));
  if(input.open()!=null)s.setOpen(input.open());if(input.disabled()!=null)s.setDisabled(input.disabled());
  if(creating||input.password()!=null&&!input.password().isEmpty()){
   if(input.password()==null||input.password().length()<8||input.password().length()>128)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Şifrə 8–128 simvol olmalıdır.");
   s.setPasswordHash(MerchantAuth.passwordHash(input.password()));if(s.getId()!=null)merchantSessions.deleteByStoreId(s.getId());
  }
  if(s.isDisabled()&&s.getId()!=null)merchantSessions.deleteByStoreId(s.getId());
 }
 @PostMapping("/stores") @Transactional public StoreView createStore(@RequestBody StoreInput input){MerchantStore s=new MerchantStore();fillStore(s,input,true);return storeView(stores.save(s));}
 @PutMapping("/stores/{id}") @Transactional public StoreView editStore(@PathVariable Long id,@RequestBody StoreInput input){MerchantStore s=stores.findById(id).orElseThrow(AdminController::missing);fillStore(s,input,false);return storeView(stores.save(s));}
 @GetMapping("/products") @Transactional(readOnly=true) public List<ProductDto> products(@RequestParam(required=false) Long storeId){return (storeId==null?products.findAll():products.findByStoreId(storeId)).stream().map(CatalogMapping::dto).toList();}
 @PostMapping("/products") @Transactional public ProductDto createProduct(@RequestBody ProductDto input){
  if(input.getStoreId()==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Mağaza seçin.");MerchantStore s=stores.findById(input.getStoreId()).orElseThrow(AdminController::missing);
  Product p=new Product();p.setStoreId(s.getId());p.setStore(s);editor.apply(p,input);return CatalogMapping.dto(products.save(p));
 }
 @PutMapping("/products/{id}") @Transactional public ProductDto editProduct(@PathVariable Long id,@RequestBody ProductDto input){
  Product p=products.findById(id).orElseThrow(AdminController::missing);if(input.getStoreId()!=null&&!input.getStoreId().equals(p.getStoreId()))throw conflict("Məhsulun mağazasını dəyişmək olmaz. Yeni mağazada ayrıca məhsul yaradın.");editor.apply(p,input);return CatalogMapping.dto(products.save(p));
 }
 @DeleteMapping("/products/{id}") @Transactional public void archive(@PathVariable Long id){Product p=products.findById(id).orElseThrow(AdminController::missing);p.setArchived(true);products.save(p);}
 @GetMapping("/categories") public List<Category> categories(){return categories.findAll();}
 private void fillCategory(Category c,CategoryInput input){
  String name=MerchantAuth.required(input.name(),150,"Kateqoriya adı");if(categories.findAll().stream().anyMatch(other->!Objects.equals(other.getId(),c.getId())&&name.equalsIgnoreCase(other.getName())))throw conflict("Bu kateqoriya artıq mövcuddur.");
  String image=input.imageUrl()==null?"":input.imageUrl().trim();if(image.length()>255||!image.isEmpty()&&!image.startsWith("https://"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"HTTPS şəkil ünvanı daxil edin.");
  String old=c.getName();c.setName(name);c.setImageUrl(image);
  if(old!=null&&!old.equals(name)){var ps=products.findAll().stream().filter(p->old.equals(p.getCategory())).toList();ps.forEach(p->p.setCategory(name));products.saveAll(ps);}
 }
 @PostMapping("/categories") @Transactional public Category createCategory(@RequestBody CategoryInput input){Category c=new Category();fillCategory(c,input);return categories.save(c);}
 @PutMapping("/categories/{id}") @Transactional public Category editCategory(@PathVariable Long id,@RequestBody CategoryInput input){Category c=categories.findById(id).orElseThrow(AdminController::missing);fillCategory(c,input);return categories.save(c);}
 @DeleteMapping("/categories/{id}") @Transactional public void deleteCategory(@PathVariable Long id){Category c=categories.findById(id).orElseThrow(AdminController::missing);if(products.findAll().stream().anyMatch(p->Objects.equals(p.getCategory(),c.getName())))throw conflict("Kateqoriyada məhsullar var. Əvvəl onları başqa kateqoriyaya köçürün.");categories.delete(c);}
 @GetMapping("/customers") public List<CustomerDto> customers(){return customerService.getAllCustomers();}
 @GetMapping("/customers/{id}") public CustomerDto customer(@PathVariable Long id){if(!customers.existsById(id))throw missing();return customerService.getCustomerById(id);}
 @PutMapping("/customers/{id}") @Transactional public CustomerDto editCustomer(@PathVariable Long id,@RequestBody AccountInput input){
  var c=customers.lockById(id).orElseThrow(AdminController::missing);
  if (Boolean.TRUE.equals(input.isDisable()) && orders.existsByCustomerIdAndStatusIn(id, List.of("CONFIRMED","DELIVERING")))
   throw conflict("Müştərinin aktiv sifarişi var. Sifariş yekunlaşdıqdan sonra hesabı bağlaya bilərsiniz.");
  if(input.fullName()!=null)c.setFullName(MerchantAuth.required(input.fullName(),150,"Ad soyad"));
  if(input.address()!=null){if(input.address().length()>255)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Ünvan ən çox 255 simvol olmalıdır.");c.setAddress(input.address());}
  if(input.isDisable()!=null)c.setIsDisable(input.isDisable());if(input.password()!=null&&!input.password().isEmpty()){accountPassword(input.password());c.setPassword(input.password());appSessions.deleteByRoleAndOwnerId("CUSTOMER",id);}
  if(Boolean.TRUE.equals(c.getIsDisable())){appSessions.deleteByRoleAndOwnerId("CUSTOMER",id);devices.deleteByRoleAndOwnerId("CUSTOMER",id);}customers.save(c);return customerService.getCustomerById(id);
 }
 @GetMapping("/couriers") public List<CourierDto> couriers(){return courierService.getAllCouriers();}
 @GetMapping("/customers/{id}/password") public Map<String,String> customerPassword(@PathVariable Long id){
  var c=customers.findById(id).orElseThrow(AdminController::missing);
  return Map.of("password",Objects.toString(c.getPassword(),""));
 }
 @GetMapping("/couriers/{id}/password") public Map<String,String> courierPassword(@PathVariable Long id){
  var c=couriers.findById(id).orElseThrow(AdminController::missing);
  return Map.of("password",Objects.toString(c.getPassword(),""));
 }
 @GetMapping("/couriers/{id}") public CourierDto courier(@PathVariable Long id){if(!couriers.existsById(id))throw missing();return courierService.getCourierById(id);}
 @PutMapping("/couriers/{id}") @Transactional public CourierDto editCourier(@PathVariable Long id,@RequestBody AccountInput input){
  var c=couriers.lockById(id).orElseThrow(AdminController::missing);
  if (Boolean.TRUE.equals(input.isDisable()) && orders.existsByCourierIdAndStatus(id,"DELIVERING"))
   throw conflict("Kuryerin aktiv sifarişi var. Sifariş yekunlaşdıqdan sonra hesabı bağlaya bilərsiniz.");
  if(input.fullName()!=null)c.setFullName(MerchantAuth.required(input.fullName(),150,"Ad soyad"));
  if(input.isDisable()!=null)c.setIsDisable(input.isDisable());if(input.isRequest()!=null && c.getVerificationStatus()==null)c.setIsRequest(input.isRequest());
  if(input.password()!=null&&!input.password().isEmpty()){accountPassword(input.password());c.setPassword(input.password());appSessions.deleteByRoleAndOwnerId("COURIER",id);}
  if(Boolean.TRUE.equals(c.getIsDisable())){appSessions.deleteByRoleAndOwnerId("COURIER",id);devices.deleteByRoleAndOwnerId("COURIER",id);}couriers.save(c);return courierService.getCourierById(id);
 }
 private void accountPassword(String password){if(password.length()<8||password.length()>128)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Yeni şifrə 8–128 simvol olmalıdır.");}
 @GetMapping("/orders") @Transactional(readOnly=true) public List<OrderDto> orders(@RequestParam(required=false) Long storeId){return (storeId==null?orders.findAll():orders.findByStoreId(storeId)).stream().sorted(Comparator.comparing(Order::getId).reversed()).map(orderService::dto).toList();}
 @GetMapping("/orders/{id}") @Transactional(readOnly=true) public Map<String,Object> order(@PathVariable Long id){
  Order o=orders.findById(id).orElseThrow(AdminController::missing);Map<String,Object> result=new HashMap<>();result.put("order",orderService.dto(o));
  if(o.getCustomerId()!=null)result.put("customer",customerService.getCustomerById(o.getCustomerId()));if(o.getCourierId()!=null)result.put("courier",courierService.getCourierById(o.getCourierId()));if(o.getStoreId()!=null)stores.findById(o.getStoreId()).ifPresent(s->result.put("store",storeView(s)));return result;
 }
 @PutMapping("/orders/{id}/cancel") @Transactional public OrderDto cancel(@PathVariable Long id){
  Order o=orders.lockById(id).orElseThrow(AdminController::missing);if(!"CONFIRMED".equals(o.getStatus())||o.getCourierId()!=null)throw conflict("Yalnız kuryerə verilməmiş sifarişi ləğv etmək olar.");o.setStatus("CANCELLED");o.setCancelReason("Sifarişi administrator ləğv etdi.");orders.save(o);
  alerts.stage(o,"CANCELLED");return orderService.dto(o);
 }
 @DeleteMapping("/orders/{id}") @Transactional public void deleteOrder(@PathVariable Long id){Order o=orders.lockById(id).orElseThrow(AdminController::missing);if(!List.of("DELIVERED","CANCELLED").contains(o.getStatus()))throw conflict("Aktiv sifarişi silmək olmaz. Əvvəl sifarişi ləğv edin.");orders.delete(o);}
 @PostMapping("/images") public Map<String,String> image(@RequestParam("file") MultipartFile file)throws java.io.IOException{return images.save(file);}
}
