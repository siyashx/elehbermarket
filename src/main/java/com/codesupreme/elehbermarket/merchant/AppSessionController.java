package com.codesupreme.elehbermarket.merchant;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
@RestController @RequestMapping("/api/v9/session") @RequiredArgsConstructor
public class AppSessionController {
 private final AppAuth auth;
 @PostMapping("/logout") public void logout(HttpServletRequest req){auth.logout(req);}
}
