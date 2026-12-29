package com.codesupreme.elehbermarket.push;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
public interface MarketAlertRepository extends JpaRepository<MarketAlert,Long> {
 List<MarketAlert> findByRoleAndOwnerId(String role,Long ownerId);
 List<MarketAlert> findTop100ByRoleAndOwnerIdOrderByIdDesc(String role,Long ownerId);
 long countByRoleAndOwnerIdAndReadAtIsNull(String role,Long ownerId);
 List<MarketAlert> findTop50ByDispatchedFalseAndNextAttemptAtBeforeOrderByIdAsc(Instant now);
 @org.springframework.data.jpa.repository.Modifying
 @org.springframework.data.jpa.repository.Query("update MarketAlert a set a.readAt=:now where a.role=:role and a.ownerId=:owner and a.readAt is null")
 int markAll(String role,Long owner,Instant now);
 @org.springframework.data.jpa.repository.Query("select a.orderId,count(a) from MarketAlert a where a.role=:role and a.ownerId=:owner and a.event='CHAT' and a.readAt is null group by a.orderId")
 List<Object[]> chatCounts(String role, Long owner);
 @org.springframework.data.jpa.repository.Modifying
 @org.springframework.data.jpa.repository.Query("update MarketAlert a set a.readAt=:now where a.role=:role and a.ownerId=:owner and a.orderId=:orderId and a.event='CHAT' and a.readAt is null and a.id<=:through")
 int readChat(String role, Long owner, Long orderId, Long through, Instant now);
 @org.springframework.data.jpa.repository.Query("select coalesce(max(a.id),0) from MarketAlert a where a.role=:role and a.ownerId=:owner and a.orderId=:orderId and a.event='CHAT' and a.readAt is null")
 long lastChat(String role,Long owner,Long orderId);
}
