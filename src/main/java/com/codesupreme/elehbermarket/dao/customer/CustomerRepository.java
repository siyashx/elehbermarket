package com.codesupreme.elehbermarket.dao.customer;

import com.codesupreme.elehbermarket.model.customer.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from Customer c where c.id = :id")
    Optional<Customer> lockById(@org.springframework.data.repository.query.Param("id") Long id);

    boolean existsByPhone(String phone);
    Optional<Customer> findByPhoneAndPassword(String phone, String password);
}
