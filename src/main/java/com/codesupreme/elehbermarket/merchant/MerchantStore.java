package com.codesupreme.elehbermarket.merchant;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="merchant_stores") @Getter @Setter @NoArgsConstructor
public class MerchantStore {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 private String name;
 @Column(unique=true) private String phone;
 @Column(length=500) private String address;
 private String passwordHash;
 private boolean open = true;
 private boolean disabled = false;
}
