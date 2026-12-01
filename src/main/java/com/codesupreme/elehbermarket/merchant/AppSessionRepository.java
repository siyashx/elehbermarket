package com.codesupreme.elehbermarket.merchant;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AppSessionRepository extends JpaRepository<AppSession,String> {void deleteByRoleAndOwnerId(String role,Long ownerId);}
