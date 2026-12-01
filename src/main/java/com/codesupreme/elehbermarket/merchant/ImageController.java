package com.codesupreme.elehbermarket.merchant;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;
import java.nio.file.*;
import java.io.*;
import java.util.*;
@RestController @RequestMapping("/api/v9/merchant") @RequiredArgsConstructor
public class ImageController {
 private final MerchantAuth auth;
 @Value("${market.upload-dir}") private String uploads;
 @PostMapping("/images") public Map<String,String> image(@RequestHeader(value="Authorization",required=false) String token,@RequestParam("file") MultipartFile file)throws IOException {
  auth.require(token);
  if(file.isEmpty() || file.getSize()>5*1024*1024)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Şəkil ən çox 5 MB olmalıdır.");
  try(ImageInputStream stream=ImageIO.createImageInputStream(file.getInputStream())) {
   var readers=ImageIO.getImageReaders(stream);if(!readers.hasNext())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"JPG və ya PNG şəkli seçin.");
   var reader=readers.next();try {
    reader.setInput(stream);String format=reader.getFormatName().toLowerCase();int w=reader.getWidth(0),h=reader.getHeight(0);
    if((!format.equals("jpeg") && !format.equals("png")) || w<1 || h<1 || (long)w*h>20000000)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Şəkil JPG/PNG olmalı, 20 megapikseldən böyük olmamalıdır.");
    String name=UUID.randomUUID()+".jpg";Path dir=Path.of(uploads);Files.createDirectories(dir);
    var source=reader.read(0);var rgb=new java.awt.image.BufferedImage(w,h,java.awt.image.BufferedImage.TYPE_INT_RGB);var g=rgb.createGraphics();g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,w,h);g.drawImage(source,0,0,null);g.dispose();ImageIO.write(rgb,"jpg",dir.resolve(name).toFile());
    return Map.of("url","https://mototaksi.az:8090/media/"+name);
   }finally{reader.dispose();}
  }
 }
}
