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
}
