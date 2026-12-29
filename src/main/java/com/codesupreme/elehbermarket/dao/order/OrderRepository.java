package com.codesupreme.elehbermarket.dao.order;

import com.codesupreme.elehbermarket.model.order.Order;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
    boolean existsByCustomerIdAndStatusIn(Long id, java.util.Collection<String> statuses);
    boolean existsByCourierIdAndStatus(Long id, String status);
    java.util.List<Order> findByCustomerIdOrderByIdAsc(Long customerId);
    java.util.Optional<Order> findByCustomerIdAndRequestId(Long customerId, String requestId);

    @org.springframework.data.jpa.repository.Query("""
        select o from Order o where o.courierId = :id or
        (o.status='CONFIRMED' and o.courierId is null and o.preparationStatus='READY'
        and :id not member of o.declinedBy and (o.orderType is null or o.expiresAt > :now)) order by o.id
        """)
    java.util.List<Order> courierFeed(@org.springframework.data.repository.query.Param("id") Long id,
        @org.springframework.data.repository.query.Param("now") java.time.Instant now);

    @org.springframework.data.jpa.repository.Query("""
        select o.id from Order o where o.orderType='SHOPPING' and o.status='CONFIRMED'
        and o.courierId is null and o.expiresAt <= :now order by o.expiresAt
        """)
    java.util.List<Long> expiredShoppingIds(@org.springframework.data.repository.query.Param("now") java.time.Instant now,
        org.springframework.data.domain.Pageable limit);

    java.util.List<Order> findByStoreId(Long storeId);
    java.util.List<Order> findByCourierId(Long courierId);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from Order o where o.id = :id")
    java.util.Optional<Order> lockById(@org.springframework.data.repository.query.Param("id") Long id);
}
