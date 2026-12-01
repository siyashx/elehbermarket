package com.codesupreme.elehbermarket.merchant;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface StoreRepository extends JpaRepository<MerchantStore,Long> {
 Optional<MerchantStore> findByPhone(String phone);
}
