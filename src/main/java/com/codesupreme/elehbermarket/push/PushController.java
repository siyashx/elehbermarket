package com.codesupreme.elehbermarket.push;
import com.codesupreme.elehbermarket.merchant.MerchantAuth;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
@RestController @RequestMapping("/api/v9/push") @lombok.RequiredArgsConstructor
public class PushController {
 private final PushAccess access;private final PushDeviceRepository devices;private final MarketAlertRepository alerts;
 public record DeviceInput(String token,String platform) {}
 @PostMapping("/devices") @Transactional public void register(@RequestParam String role,@RequestBody DeviceInput input,HttpServletRequest req){
  var who=access.require(role,req);String token=input.token();
  if(token==null||token.length()<20||token.length()>2048||!Set.of("android","ios").contains(Objects.toString(input.platform(),""))||("ADMIN".equals(role)&&!"android".equals(input.platform())))throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  String hash=MerchantAuth.digest(token);var d=devices.findById(hash).orElseGet(PushDevice::new);d.setTokenHash(hash);d.setToken(token);d.setRole(role);d.setOwnerId(who.ownerId());d.setPlatform(input.platform());if(d.getUpdatedAt()==null || !who.sessionHash().equals(d.getSessionHash()))d.setUpdatedAt(Instant.now());d.setSessionHash(who.sessionHash());devices.save(d);
 }
 @DeleteMapping("/devices") @Transactional public void unregister(@RequestParam String role,@RequestBody DeviceInput input,HttpServletRequest req){
  var who=access.require(role,req);if(input.token()==null)return;
  devices.findById(MerchantAuth.digest(input.token())).filter(d->who.role().equals(d.getRole())&&who.ownerId().equals(d.getOwnerId())).ifPresent(devices::delete);
 }
 @GetMapping("/inbox") @Transactional(readOnly=true) public Map<String,Object> inbox(@RequestParam String role,HttpServletRequest req){
  var who=access.require(role,req);
  Map<String,Long> chats=new HashMap<>();
  for (Object[] row:alerts.chatCounts(role,who.ownerId())) chats.put(row[0].toString(),(Long)row[1]);
  return Map.of("items",alerts.findTop100ByRoleAndOwnerIdOrderByIdDesc(role,who.ownerId()),"unread",alerts.countByRoleAndOwnerIdAndReadAtIsNull(role,who.ownerId()),"chats",chats);
 }
 @PutMapping("/chats/{id}/read") @Transactional
 public void chat(@RequestParam String role,@PathVariable Long id,@RequestParam Long through,HttpServletRequest req) {
   var who=access.require(role,req);
   alerts.readChat(role,who.ownerId(),id,through,Instant.now());
 }
 @PutMapping("/inbox/read-all") @Transactional public void readAll(@RequestParam String role,HttpServletRequest req){var who=access.require(role,req);alerts.markAll(role,who.ownerId(),Instant.now());}
 @PutMapping("/inbox/{id}/read") @Transactional public void read(@RequestParam String role,@PathVariable Long id,HttpServletRequest req){
  var who=access.require(role,req);var a=alerts.findById(id).filter(v->role.equals(v.getRole())&&who.ownerId().equals(v.getOwnerId())).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));a.setReadAt(Instant.now());alerts.save(a);
 }
}
