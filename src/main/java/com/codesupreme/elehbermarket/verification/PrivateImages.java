package com.codesupreme.elehbermarket.verification;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.*;

@Service
public class PrivateImages {
    private final ObjectMapper json;
    private final List<String> keys;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
    private static final int LIMIT = 3 * 1024 * 1024;
    private static final int WIDTH = 768;

    public PrivateImages(ObjectMapper json, @Value("${MARKET_IMGBB_KEYS:}") String keys) {
        this.json = json;
        this.keys = Arrays.stream(keys.split(",")).map(String::trim).filter(k -> !k.isBlank()).distinct().limit(3).toList();
    }

    // Only opaque lossless pixels leave the server. The per-photo decryption key
    // stays in the DB reference and is discarded on replacement/reset/deletion.
    public String upload(String base64) {
        byte[] bytes;
        try {
            if (base64 == null || base64.length() > LIMIT * 4 / 3) throw new IOException();
            bytes = Base64.getDecoder().decode(base64);
            checkImage(bytes);
        } catch (Exception invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Şəkil JPEG və ya PNG formatında, 3 MB-dək olmalıdır.");
        }
        try {
            var generator = KeyGenerator.getInstance("AES");
            generator.init(256);
            var key = generator.generateKey();
            var nonce = new byte[12];
            new SecureRandom().nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE,key,new GCMParameterSpec(128,nonce));
            byte[] encrypted = cipher.doFinal(bytes);
            byte[] png = pack(ByteBuffer.allocate(4+nonce.length+encrypted.length)
                .putInt(encrypted.length).put(nonce).put(encrypted).array());
            String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(key.getEncoded());
            for (String apiKey:keys) {
                try {
                    String link = post(apiKey,png);
                    if (allowed(link)) return secret+"|"+link;
                } catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception unavailable) {
                    // Do not log URLs, keys, images or upstream response bodies.
                }
            }
        } catch (Exception invalid) {
            throw unavailable();
        }
        throw unavailable();
    }

    private static void checkImage(byte[] bytes) throws Exception {
        try (var stream = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var it = ImageIO.getImageReaders(stream);
            if (!it.hasNext()) throw new IOException();
            var reader = it.next();
            try {
                reader.setInput(stream);
                if (!Set.of("JPEG","PNG").contains(reader.getFormatName().toUpperCase(Locale.ROOT))
                    || (long)reader.getWidth(0)*reader.getHeight(0)>12000000L) throw new IOException();
                reader.read(0);
            } finally { reader.dispose(); }
        }
    }

    static boolean allowed(String link) {
        URI uri = URI.create(link);
        return link.length()<452 && "https".equals(uri.getScheme()) && "i.ibb.co".equals(uri.getHost())
            && uri.getUserInfo()==null && uri.getPort()==-1;
    }

    String post(String apiKey,byte[] png) throws Exception {
        var boundary = "Market"+UUID.randomUUID();
        var body = HttpRequest.BodyPublishers.concat(
            HttpRequest.BodyPublishers.ofString("--"+boundary+"\r\nContent-Disposition: form-data; name=\"key\"\r\n\r\n"+apiKey+
                "\r\n--"+boundary+"\r\nContent-Disposition: form-data; name=\"image\"; filename=\"photo.png\"\r\nContent-Type: image/png\r\n\r\n"),
            HttpRequest.BodyPublishers.ofByteArray(png),
            HttpRequest.BodyPublishers.ofString("\r\n--"+boundary+"--\r\n"));
        var request=HttpRequest.newBuilder(URI.create("https://api.imgbb.com/1/upload"))
            .timeout(Duration.ofSeconds(18)).header("Content-Type","multipart/form-data; boundary="+boundary).POST(body).build();
        var response=client.send(request,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode()!=200) throw new IOException();
        return json.readTree(response.body()).path("data").path("url").asText();
    }

    byte[] download(String url) throws Exception {
        if (!allowed(url)) throw new IOException();
        var req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(18)).GET().build();
        var result=client.send(req,HttpResponse.BodyHandlers.ofInputStream());
        try(var body=result.body()) {
            if (result.statusCode()!=200) throw new IOException();
            return body.readNBytes(LIMIT+65536);
        }
    }

    public String read(String reference) {
        if (reference==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Şəkil yoxdur.");
        try {
            int split=reference.indexOf('|');
            var key = new SecretKeySpec(Base64.getUrlDecoder().decode(reference.substring(0,split)),"AES");
            var buffer = unpack(download(reference.substring(split+1)));
            int length = buffer.getInt();
            byte[] nonce=new byte[12];
            buffer.get(nonce);
            if (length<16 || length>LIMIT+16 || length>buffer.remaining()) throw new IOException();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,nonce));
            return Base64.getEncoder().encodeToString(cipher.doFinal(buffer.array(),buffer.position(),length));
        } catch (Exception failed) { throw unavailable(); }
    }

    private static byte[] pack(byte[] data) throws IOException {
        var image=new BufferedImage(WIDTH,(data.length+WIDTH*3-1)/(WIDTH*3),BufferedImage.TYPE_INT_RGB);
        for(int i=0;i<data.length;i+=3){
            int rgb=(data[i]&255)<<16;
            if(i+1<data.length) rgb|=(data[i+1]&255)<<8;
            if(i+2<data.length) rgb|=data[i+2]&255;
            image.setRGB(i/3%WIDTH,i/3/WIDTH,rgb);
        }
        var out=new ByteArrayOutputStream();
        ImageIO.write(image,"png",out);
        return out.toByteArray();
    }

    private static ByteBuffer unpack(byte[] png) throws IOException {
        try(var in=ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
            var reader=ImageIO.getImageReadersByFormatName("PNG").next();
            try {
                reader.setInput(in);
                if(reader.getWidth(0)!=WIDTH || reader.getHeight(0)>LIMIT/(WIDTH*3)+1) throw new IOException();
                var image=reader.read(0);
                var buffer=ByteBuffer.allocate(WIDTH*image.getHeight()*3);
                for(int y=0;y<image.getHeight();y++) for(int x=0;x<WIDTH;x++){
                    int rgb=image.getRGB(x,y);
                    buffer.put((byte)(rgb>>16)).put((byte)(rgb>>8)).put((byte)rgb);
                }
                return buffer.flip();
            } finally { reader.dispose(); }
        }
    }

    static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Şəkil xidməti əlçatan deyil. Yenidən cəhd edin.");
    }
}
