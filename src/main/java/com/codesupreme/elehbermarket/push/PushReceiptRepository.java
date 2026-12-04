package com.codesupreme.elehbermarket.push;
public interface PushReceiptRepository extends org.springframework.data.jpa.repository.JpaRepository<PushReceipt,String> {
 void deleteByIdStartingWith(String prefix);
}
