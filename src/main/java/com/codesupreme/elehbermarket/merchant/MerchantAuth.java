package com.codesupreme.elehbermarket.merchant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
@Service @RequiredArgsConstructor
public class MerchantAuth {
 private final StoreRepository stores;
 private final SessionRepository sessions;
 private static final SecureRandom RANDOM=new SecureRandom();
 public record StoreView(Long id,String name,String phone,String address,boolean open) {}
 public record LoginView(String token, StoreView store) {}
 public StoreView view(MerchantStore s) {return new StoreView(s.getId(),s.getName(),s.getPhone(),s.getAddress(),s.isOpen());}
 public static String passwordHash(String password) {
  byte[] salt=new byte[16]; RANDOM.nextBytes(salt);
  return Base64.getEncoder().encodeToString(salt)+":"+Base64.getEncoder().encodeToString(derive(password,salt));
 }
 private static byte[] derive(String password,byte[] salt) {
  PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,210000,256);
  try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
  catch(Exception e){throw new IllegalStateException(e);} finally {spec.clearPassword();}
 }
 public static boolean verifyPassword(String password,String hash) {
  if(password==null || password.length()>128 || hash==null)return false;
  try {String[] p=hash.split(":");return MessageDigest.isEqual(derive(password,Base64.getDecoder().decode(p[0])),Base64.getDecoder().decode(p[1]));}
  catch(Exception e){return false;}
 }
 public static String digest(String token) {
  try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}
  catch(Exception e){throw new IllegalStateException(e);}
 }
 public MerchantStore require(String header) {
  if(header==null || !header.startsWith("Bearer ")) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Hesabınıza daxil olun.");
  MerchantSession session=sessions.findById(digest(header.substring(7))).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Sessiya bitib."));
  if(session.getExpiresAt().isBefore(Instant.now())) {sessions.delete(session);throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Sessiya bitib.");}
  MerchantStore store=(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive() && !org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly() ? stores.lockById(session.getStoreId()) : stores.findById(session.getStoreId())).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  if(store.isDisabled())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Mağaza hesabı bloklanıb.");return store;
 }
 public static String phone(String raw) {
  String v=raw==null?"":raw.trim();
  if(v.equals("elehbermarket")) return v;
  v=v.replaceAll("[^0-9]",""); if(v.startsWith("0"))v="994"+v.substring(1); if(v.length()==9)v="994"+v;
  if(!v.matches("994[0-9]{9}"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Telefon nömrəsi düzgün deyil.");return v;
 }
 public static String required(String value,int max,String label) {
  if(value==null || value.trim().isEmpty() || value.trim().length()>max)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,label+" düzgün deyil.");return value.trim();
 }
 public void checkPassword(String password) {
  if(password==null || password.length()<8 || password.length()>128)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Şifrə 8–128 simvol olmalıdır.");
 }
 public LoginView login(String phone,String password) {
  MerchantStore store=stores.findByPhone(phone(phone)).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Telefon və ya şifrə yanlışdır."));
  if(password==null || password.length()>128 || !verifyPassword(password,store.getPasswordHash()))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Telefon və ya şifrə yanlışdır.");
  if(store.isDisabled())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Mağaza hesabı bloklanıb.");
  return session(store);
 }
 public LoginView session(MerchantStore store) {
  byte[] bytes=new byte[32];RANDOM.nextBytes(bytes);String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  MerchantSession s=new MerchantSession();s.setTokenHash(digest(token));s.setStoreId(store.getId());s.setExpiresAt(Instant.now().plus(30,ChronoUnit.DAYS));sessions.save(s);
  return new LoginView(token,view(store));
 }
 public void logout(String header) {require(header);sessions.deleteById(digest(header.substring(7)));}
 public boolean passwordMatches(String password,MerchantStore s) {return password!=null && password.length()<=128 && verifyPassword(password,s.getPasswordHash());}
}
