package com.codesupreme.elehbermarket.admin;
import com.codesupreme.elehbermarket.merchant.MerchantAuth;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
@Service
public class AdminAccess {
 @Value("${market.admin-app-key-hash:}") private String configuredHash;
 public void require(String key){
  if(key==null||key.length()<32||key.length()>128||configuredHash.length()!=64||!MessageDigest.isEqual(MerchantAuth.digest(key).getBytes(StandardCharsets.US_ASCII),configuredHash.getBytes(StandardCharsets.US_ASCII)))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Sorğu qəbul edilmədi.");
 }
}
