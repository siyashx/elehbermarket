package com.codesupreme.elehbermarket.model.courier;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.util.Date;

@Entity
@Table(name = "couriers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Courier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String fullName;

    private String phone;

    private String imageUrl;

    private String password;
    @Column(length=16) private String verificationStatus;
    @com.fasterxml.jackson.annotation.JsonIgnore @Column(length=512) private String selfieRef;
    @com.fasterxml.jackson.annotation.JsonIgnore @Column(length=512) private String frontRef;
    @com.fasterxml.jackson.annotation.JsonIgnore @Column(length=512) private String backRef;

    public boolean approved() { return verificationStatus == null || "APPROVED".equals(verificationStatus); }
    public boolean complete() { return selfieRef != null && frontRef != null && backRef != null; }

    private Boolean isRequest;

    private Boolean isDisable;

    @CreationTimestamp
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;
}
