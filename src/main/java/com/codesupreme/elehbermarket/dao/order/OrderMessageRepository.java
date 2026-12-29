package com.codesupreme.elehbermarket.dao.order;

import com.codesupreme.elehbermarket.model.order.OrderMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface OrderMessageRepository extends JpaRepository<OrderMessage, Long> {
    List<OrderMessage> findTop100ByOrderIdAndIdGreaterThanOrderByIdAsc(Long orderId, Long afterId);
    Optional<OrderMessage> findByOrderIdAndSenderRoleAndRequestId(Long orderId, String senderRole, String requestId);
}
