package com.codesupreme.elehbermarket.model.product;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private Double price;

    private String unit;

    private String imageUrl;

    private String category;
    @Column(name="store_id")
    private Long storeId;
    private Boolean available;
    private Boolean archived;
    @ManyToOne(fetch=FetchType.EAGER)
    @JoinColumn(name="store_id", insertable=false, updatable=false)
    private com.codesupreme.elehbermarket.merchant.MerchantStore store;
}
