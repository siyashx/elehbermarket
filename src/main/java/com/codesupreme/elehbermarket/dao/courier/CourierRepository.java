package com.codesupreme.elehbermarket.dao.courier;

import com.codesupreme.elehbermarket.model.courier.Courier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CourierRepository extends JpaRepository<Courier, Long> {

    boolean existsByPhone(String phone);
    Optional<Courier> findByPhoneAndPassword(String phone, String password);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from Courier c where c.id = :id")
    Optional<Courier> lockById(@org.springframework.data.repository.query.Param("id") Long id);

}
