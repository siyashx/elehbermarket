package com.codesupreme.elehbermarket.dao.order;

import com.codesupreme.elehbermarket.model.order.Order;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
    java.util.List<Order> findByStoreId(Long storeId);
    java.util.List<Order> findByCourierId(Long courierId);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from Order o where o.id = :id")
    java.util.Optional<Order> lockById(@org.springframework.data.repository.query.Param("id") Long id);
}
