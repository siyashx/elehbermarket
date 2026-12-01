package com.codesupreme.elehbermarket.merchant;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;
import java.io.IOException;
@RestController @RequestMapping("/api/v9/merchant") @RequiredArgsConstructor
public class ImageController {
 private final MerchantAuth auth;
 private final ImageStorage storage;
 @PostMapping("/images") public Map<String,String> image(@RequestHeader(value="Authorization",required=false) String token,@RequestParam("file") MultipartFile file)throws IOException {auth.require(token);return storage.save(file);}
}
