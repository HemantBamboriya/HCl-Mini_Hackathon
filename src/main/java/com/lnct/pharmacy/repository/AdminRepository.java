package com.lnct.pharmacy.repository;

import com.lnct.pharmacy.entity.Admin;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.EntityGraph;

@Repository
public interface AdminRepository extends JpaRepository<Admin, Long> {
    @EntityGraph(attributePaths = "store") Optional<Admin> findByUsername(String username);
    @EntityGraph(attributePaths = "store") Optional<Admin> findByEmailIgnoreCase(String email);
    List<Admin> findByStoreIdOrderByUsername(Long storeId);
}
