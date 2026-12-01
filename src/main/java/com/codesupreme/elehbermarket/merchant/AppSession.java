package com.codesupreme.elehbermarket.merchant;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
@Entity @Table(name="app_sessions") @Getter @Setter @NoArgsConstructor
public class AppSession {
 @Id private String tokenHash;
 private String role;
 private Long ownerId;
 private Instant expiresAt;
}
