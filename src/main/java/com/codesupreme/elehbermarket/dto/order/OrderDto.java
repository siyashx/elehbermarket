package com.codesupreme.elehbermarket.dto.order;

import lombok.*;

import java.util.Date;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderDto {
    private Long id;
    private Long customerId;
    private Long courierId;
    private Long storeId;
    private String storeName;
    private String storeAddress;
    private String storePhone;
    private String preparationStatus;
    private List<ProductItemDto> products;
    private String date;
    private String address;
    private String status;
    private Double price;
    private String description;
    private String orderType;
    private String building;
    private String block;
    private String floor;
    private String blockCode;
    private java.time.Instant expiresAt;
    private String cancelReason;
    private String cancelCode;
    private String courierNote;
    private boolean hasReceipt;
    private String requestId;
    private Boolean deliveryFeeAccepted;
    private java.math.BigDecimal goodsAmount;
    private Integer deliveryFee;
    private String courierPhone;
    private String courierName;
    private String customerPhone;
    private String customerName;
    private Boolean isDisable;
    private Date createdAt;
}
