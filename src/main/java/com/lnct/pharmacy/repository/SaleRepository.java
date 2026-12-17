package com.lnct.pharmacy.repository;

import com.lnct.pharmacy.entity.Sale;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long> {
    List<Sale> findBySaleTimeBetweenOrderBySaleTimeDesc(LocalDateTime from, LocalDateTime to);
    List<Sale> findByStoreIdAndSaleTimeBetweenOrderBySaleTimeDesc(Long storeId, LocalDateTime from, LocalDateTime to);
    Optional<Sale> findByIdAndStoreId(Long id, Long storeId);
    @Query("select s.billNumber from Sale s where s.store.id = :storeId")
    List<String> findBillNumbersByStoreId(@Param("storeId") Long storeId);
}
