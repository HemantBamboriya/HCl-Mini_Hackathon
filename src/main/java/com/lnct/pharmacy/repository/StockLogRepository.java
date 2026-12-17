package com.lnct.pharmacy.repository;

import com.lnct.pharmacy.entity.StockLog;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StockLogRepository extends JpaRepository<StockLog, Long> {
    @Query("select log from StockLog log where log.store.id = :storeId order by log.createdAt desc, log.id desc")
    List<StockLog> findLatestByStoreId(@Param("storeId") Long storeId, Pageable pageable);
}
