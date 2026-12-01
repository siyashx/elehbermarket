package com.codesupreme.elehbermarket.admin;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="admin_users") @Getter @Setter @NoArgsConstructor
public class AdminUser {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(unique=true) private String username;
 private String passwordHash;
 private boolean enabled=true;
}
