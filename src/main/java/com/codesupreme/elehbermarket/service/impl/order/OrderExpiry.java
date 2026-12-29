package com.codesupreme.elehbermarket.service.impl.order;

import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class OrderExpiry {
    private final OrderRepository orders;
    private final ShoppingOrders shopping;

    // Persisted deadlines also cover server restarts. Recheck under the same
    // row lock as pickup, with a short transaction for each overdue order.
    @Scheduled(fixedDelay = 3000)
    public void sweep() {
        for (Long id : orders.expiredShoppingIds(Instant.now(), PageRequest.of(0, 100))) {
            shopping.expire(id);
        }
    }
}
