package com.codesupreme.elehbermarket.push;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
@Entity @Table(name="market_alerts") @Getter @Setter @NoArgsConstructor
public class MarketAlert {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(length=16,nullable=false) private String role;
 @Column(nullable=false) private Long ownerId;
 private Long orderId;
 @Column(unique=true) private Long legacyNotificationId;
 @Column(length=40,nullable=false) private String event;
 @Column(nullable=false) private String title;
 @Column(length=1000,nullable=false) private String message;
 @Column(nullable=false) private Instant createdAt;
 private Instant readAt;
 @Column(nullable=false) private boolean dispatched;
 @Column(nullable=false) private int attempts;
 @Column(nullable=false) private Instant nextAttemptAt;
}
