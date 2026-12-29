package com.codesupreme.elehbermarket.model.order;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "order_messages", uniqueConstraints =
    @UniqueConstraint(columnNames = {"order_id", "sender_role", "request_id"}))
@Getter @Setter @NoArgsConstructor
public class OrderMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "order_id", nullable = false)
    private Long orderId;
    @Column(name = "sender_role", length = 16, nullable = false)
    private String senderRole;
    @Column(name = "request_id", length = 64, nullable = false)
    private String requestId;
    @Column(length = 1000, nullable = false)
    private String body;
    @Column(nullable = false)
    private Instant createdAt;
}
