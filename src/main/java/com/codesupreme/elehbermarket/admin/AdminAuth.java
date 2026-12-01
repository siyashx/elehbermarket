package com.codesupreme.elehbermarket.admin;
import com.codesupreme.elehbermarket.merchant.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.security.SecureRandom;
import java.util.Base64;
@Service @RequiredArgsConstructor
public class AdminAuth {
 private final AdminUserRepository users;
 private final AppSessionRepository sessions;
 public record View(Long id,String username) {}
 public record Login(String token,View admin) {}
 public View view(AdminUser u){return new View(u.getId(),u.getUsername());}
 public AdminUser require(String header){
  if(header==null||!header.startsWith("Bearer "))throw denied();
  AppSession s=sessions.findById(MerchantAuth.digest(header.substring(7))).filter(v->"ADMIN".equals(v.getRole())&&v.getExpiresAt().isAfter(Instant.now())).orElseThrow(this::denied);
  return users.findById(s.getOwnerId()).filter(AdminUser::isEnabled).orElseThrow(this::denied);
 }
 public Login login(String username,String password){
  AdminUser u=users.findByUsername(username==null?"":username.trim()).filter(AdminUser::isEnabled).orElseThrow(this::denied);
  if(!MerchantAuth.verifyPassword(password,u.getPasswordHash()))throw denied();
  byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  AppSession s=new AppSession();s.setTokenHash(MerchantAuth.digest(token));s.setRole("ADMIN");s.setOwnerId(u.getId());s.setExpiresAt(Instant.now().plusSeconds(43200));sessions.save(s);return new Login(token,view(u));
 }
 public void logout(String header){require(header);sessions.deleteById(MerchantAuth.digest(header.substring(7)));}
 private ResponseStatusException denied(){return new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Admin giriş məlumatları yanlışdır və ya sessiya bitib.");}
}
