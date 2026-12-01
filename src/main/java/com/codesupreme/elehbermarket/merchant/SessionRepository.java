package com.codesupreme.elehbermarket.merchant;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SessionRepository extends JpaRepository<MerchantSession,String> {void deleteByStoreId(Long storeId);}
