package com.codesupreme.elehbermarket.push;
import com.codesupreme.elehbermarket.merchant.*;
import com.codesupreme.elehbermarket.admin.AdminAccess;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
@Service @lombok.RequiredArgsConstructor
public class PushAccess {
 private final AppAuth apps; private final MerchantAuth merchants; private final AdminAccess admins;
 public record Principal(String role,Long ownerId,String sessionHash) {}
 public Principal require(String role,HttpServletRequest req){
  String header=req.getHeader("Authorization");
  if("ADMIN".equals(role)){String key=req.getHeader("X-Admin-App-Key");admins.require(key);return new Principal(role,0L,MerchantAuth.digest(key));}
  if("MERCHANT".equals(role)){var s=merchants.require(header);return new Principal(role,s.getId(),MerchantAuth.digest(header.substring(7)));}
  if(!"CUSTOMER".equals(role)&&!"COURIER".equals(role))throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  var s=apps.require(header);if(!role.equals(s.getRole()))throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  return new Principal(role,s.getOwnerId(),s.getTokenHash());
 }
}
