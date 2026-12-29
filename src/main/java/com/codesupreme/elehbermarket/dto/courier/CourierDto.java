package com.codesupreme.elehbermarket.dto.courier;

import lombok.*;

import java.util.Date;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CourierDto {
    private Long id;
    private String fullName;
    private String phone;
    private String imageUrl;
    @com.fasterxml.jackson.annotation.JsonProperty(access=com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    private String password;
    private String sessionToken;
    private String verificationStatus;
    private Boolean isRequest;
    private Boolean isDisable;
    private Date createdAt;
}
