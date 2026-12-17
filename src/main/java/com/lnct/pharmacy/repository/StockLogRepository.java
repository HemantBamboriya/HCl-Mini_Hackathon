package com.lnct.pharmacy.repository;

import com.lnct.pharmacy.entity.StockLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StockLogRepository extends JpaRepository<StockLog, Long> {
    List<StockLog> findTop100ByOrderByCreatedAtDesc();
    List<StockLog> findTop100ByStoreIdOrderByCreatedAtDesc(Long storeId);
}
