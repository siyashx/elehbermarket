package com.codesupreme.elehbermarket.merchant;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.beans.factory.annotation.Value;
import jakarta.servlet.http.*;
import java.util.concurrent.ConcurrentHashMap;
import java.nio.file.Path;
@Configuration
@lombok.RequiredArgsConstructor
public class MerchantWebConfig implements WebMvcConfigurer {
 private final AppAuth appAuth;
 private final com.codesupreme.elehbermarket.admin.AdminAccess adminAccess;
 @Value("${market.merchant-enabled:false}") private boolean merchantEnabled;
 @Value("${market.upload-dir}") private String uploads;
 public void addResourceHandlers(ResourceHandlerRegistry r){r.addResourceHandler("/media/**").addResourceLocations(Path.of(uploads).toAbsolutePath().toUri().toString()+"/");}
 public void addInterceptors(InterceptorRegistry r){
  r.addInterceptor(new HandlerInterceptor(){
   record Limit(long start,int count) {}
   private final ConcurrentHashMap<String,Limit> attempts=new ConcurrentHashMap<>();
   public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler)throws Exception {
    if(handler instanceof org.springframework.web.method.HandlerMethod h && com.codesupreme.elehbermarket.admin.AdminController.class.isAssignableFrom(h.getBeanType()))adminAccess.require(req.getHeader("X-Admin-App-Key"));
    appAuth.check(req);
    String path=org.springframework.web.util.UrlPathHelper.defaultInstance.getLookupPathForRequest(req),method=req.getMethod();
    if(!merchantEnabled && (path.startsWith("/api/v9/merchant/") ||
       (path.startsWith("/api/v9/push/") && "MERCHANT".equals(req.getParameter("role"))) ||
       (!"GET".equals(method) && path.matches("/api/v9/admin/(stores|products|categories|images)(/.*)?")))) {
      res.sendError(410,"Mağaza xidməti müvəqqəti dayandırılıb.");return false;
    }
    if(path.equals("/api/v9/category") || path.startsWith("/api/v9/category/"))if(!method.equals("GET") && !method.equals("OPTIONS")){res.sendError(403,"Kateqoriya dəyişikliklərinə icazə yoxdur.");return false;}
    if(method.equals("POST") && (path.equals("/api/v9/merchant/login") || path.equals("/api/v9/merchant/register"))){
     long now=System.currentTimeMillis();if(attempts.size()>10000)attempts.entrySet().removeIf(e->now-e.getValue().start()>600000);
     Limit limit=attempts.compute(req.getRemoteAddr(),(key,old)->old==null || now-old.start()>600000?new Limit(now,1):new Limit(old.start(),old.count()+1));
     if(limit.count()>30){res.sendError(429,"Çox sayda cəhd. 10 dəqiqə sonra yoxlayın.");return false;}
    }return true;
   }
  });
 }
 public void addCorsMappings(CorsRegistry r){r.addMapping("/api/v9/**").allowedOrigins("*").allowedMethods("GET","POST","PUT","DELETE","OPTIONS").allowedHeaders("Content-Type","Authorization","X-Admin-App-Key");}
}
