package com.codesupreme.elehbermarket.merchant;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface StoreRepository extends JpaRepository<MerchantStore,Long> {
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @org.springframework.data.jpa.repository.Query("select s from MerchantStore s where s.id = :id")
 Optional<MerchantStore> lockById(@org.springframework.data.repository.query.Param("id") Long id);
 Optional<MerchantStore> findByPhone(String phone);
}
