package com.codesupreme.elehbermarket.model.order;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.util.Date;
import java.util.List;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String date;

    @Column(length=2000)
    private String address;

    private String status;

    private Long customerId;
    private Long courierId;
    private Long storeId;
    private String preparationStatus;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "order_products", joinColumns = @JoinColumn(name = "order_id"))
    private List<ProductItem> products;


    private Double price;

    @Column(length=1000)
    private String description;
    @Column(length=16)
    private String orderType;
    @Column(length=80)
    private String building;
    @Column(name="block_number", length=80)
    private String block;
    @Column(name="floor_number", length=80)
    private String floor;
    @Column(length=80)
    private String blockCode;
    private java.time.Instant expiresAt;
    private String cancelReason;
    @Column(length=64)
    private String requestId;
    @Column(precision=5,scale=2)
    private java.math.BigDecimal goodsAmount;

    public boolean shopping() {
        return "SHOPPING".equals(orderType);
    }
    public boolean available(java.time.Instant now) {
        return "CONFIRMED".equals(status) && courierId == null && "READY".equals(preparationStatus)
                && (!shopping() || (expiresAt != null && expiresAt.isAfter(now)));
    }

    private Boolean isDisable;

    @CreationTimestamp
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;
}
