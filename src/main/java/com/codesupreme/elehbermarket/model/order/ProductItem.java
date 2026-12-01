package com.codesupreme.elehbermarket.model.order;

import jakarta.persistence.*;
import lombok.*;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductItem {
    private Long productId;
    private Integer quantity;
    private String snapshotName;
    private Double snapshotPrice;
    private String snapshotUnit;
    private String snapshotImageUrl;
    private String snapshotCategory;
}

