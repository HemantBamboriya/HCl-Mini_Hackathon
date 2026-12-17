package com.lnct.pharmacy.repository;

import com.lnct.pharmacy.entity.Sale;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long> {
    List<Sale> findBySaleTimeBetweenOrderBySaleTimeDesc(LocalDateTime from, LocalDateTime to);
    long countBySaleTimeBetween(LocalDateTime from, LocalDateTime to);
}
