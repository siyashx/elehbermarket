package com.codesupreme.elehbermarket.push;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface PushDeviceRepository extends JpaRepository<PushDevice,String> {
 List<PushDevice> findByRoleAndOwnerId(String role,Long ownerId);
 void deleteBySessionHash(String hash);
 void deleteByRoleAndOwnerId(String role,Long ownerId);
}
