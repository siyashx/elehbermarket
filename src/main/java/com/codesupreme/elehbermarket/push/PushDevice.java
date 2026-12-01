package com.codesupreme.elehbermarket.push;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
@Entity @Table(name="push_devices") @Getter @Setter @NoArgsConstructor
public class PushDevice {
 @Id @Column(length=64) private String tokenHash;
 @Column(length=2048,nullable=false) private String token;
 @Column(length=16,nullable=false) private String role;
 @Column(nullable=false) private Long ownerId;
 @Column(length=16,nullable=false) private String platform;
 @Column(length=64,nullable=false) private String sessionHash;
 @Column(nullable=false) private Instant updatedAt;
}
