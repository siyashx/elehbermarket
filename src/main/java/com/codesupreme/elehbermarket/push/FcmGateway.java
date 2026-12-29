package com.codesupreme.elehbermarket.push;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.*;
import com.google.firebase.messaging.*;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.FileInputStream;
import java.util.Map;
@Service
public class FcmGateway {
 @Value("${market.firebase-credentials:}") private String credentials;
 @Value("${market.firebase-project:bakuappcraft-notifications}") private String project;
 private FirebaseApp app;
 public enum Result { SENT, INVALID, RETRY }
 @PostConstruct void initialize()throws Exception{
  if(credentials.isBlank())return;
  try(var input=new FileInputStream(credentials)){app=FirebaseApp.initializeApp(FirebaseOptions.builder().setCredentials(GoogleCredentials.fromStream(input)).setProjectId(project).setConnectTimeout(10000).setReadTimeout(15000).build(),"elehbermarket-push");}
 }
 public boolean enabled(){return app!=null;}
 public Result send(PushDevice device,MarketAlert alert){
  if(app==null)return Result.RETRY;
  try{
   var message=Message.builder().setToken(device.getToken()).setNotification(Notification.builder().setTitle(alert.getTitle()).setBody(alert.getMessage()).build())
    .putAllData(Map.of("alertId",alert.getId().toString(),"orderId",alert.getOrderId()==null?"":alert.getOrderId().toString(),"event",alert.getEvent(),"role",alert.getRole(),"ownerId",alert.getOwnerId().toString()))
    .setAndroidConfig(AndroidConfig.builder().setPriority(AndroidConfig.Priority.HIGH).setNotification(AndroidNotification.builder().setChannelId("market_alerts_v2").setIcon("ic_stat_market").setSound("market_chime").setTag("market-alert-"+alert.getId()).build()).build())
    .setApnsConfig(ApnsConfig.builder().putHeader("apns-push-type","alert").putHeader("apns-priority","10").putHeader("apns-collapse-id","market-alert-"+alert.getId()).setAps(Aps.builder().setSound("market_chime.wav").setContentAvailable(true).build()).build()).build();
   FirebaseMessaging.getInstance(app).send(message);return Result.SENT;
  }catch(FirebaseMessagingException e){
   if(e.getMessagingErrorCode()==MessagingErrorCode.UNREGISTERED)return Result.INVALID;
   org.slf4j.LoggerFactory.getLogger(getClass()).warn("FCM delivery failed: {}",e.getMessagingErrorCode());return Result.RETRY;
  }catch(Exception e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("FCM delivery failed: {}",e.getClass().getSimpleName());return Result.RETRY;}
 }
 @PreDestroy void close(){if(app!=null)app.delete();}
}
