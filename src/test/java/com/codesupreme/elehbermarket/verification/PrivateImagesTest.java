package com.codesupreme.elehbermarket.verification;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PrivateImagesTest {
    static String sample() throws Exception {
        var img=new BufferedImage(340,320,BufferedImage.TYPE_INT_RGB);
        Random r=new Random(321);
        for(int y=0;y<320;y++) for(int x=0;x<340;x++) img.setRGB(x,y,r.nextInt());
        var out=new ByteArrayOutputStream();
        ImageIO.write(img,"jpeg",out);
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }
    @Test void fallbackAndPrivateRoundTrip() throws Exception {
        List<String> tried=new ArrayList<>();
        var images=new PrivateImages(new ObjectMapper(),"one,two,three"){
            byte[] pixels;
            String post(String key,byte[] png) throws Exception {
                tried.add(key);
                if(!"three".equals(key)) throw new IOException();
                pixels=png;
                return "https://i.ibb.co/example/photo.png";
            }
            byte[] download(String link) {return pixels;}
        };
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->images.upload("bad"));
        var data=sample();
        var ref=images.upload(data);
        assertEquals(List.of("one","two","three"),tried);
        assertNotEquals(data,Base64.getEncoder().encodeToString(images.pixels));
        assertEquals(data,images.read(ref));
        assertFalse(PrivateImages.allowed("https://example.org/upload"));
    }
    @Test @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="TEST_IMGBB_SYNTHETIC",matches="true")
    void syntheticRoundTrip() throws Exception {
        var images=new PrivateImages(new ObjectMapper(),System.getenv("MARKET_IMGBB_KEYS"));
        var data=sample();
        assertTrue(data.equals(images.read(images.upload(data))));
    }
}
