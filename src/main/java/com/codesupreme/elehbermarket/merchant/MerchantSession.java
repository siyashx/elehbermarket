package com.codesupreme.elehbermarket.merchant;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
@Entity @Table(name="merchant_sessions") @Getter @Setter @NoArgsConstructor
public class MerchantSession {
 @Id private String tokenHash;
 private Long storeId;
 private Instant expiresAt;
}
