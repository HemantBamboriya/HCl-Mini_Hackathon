package com.lnct.pharmacy.repository;

import com.lnct.pharmacy.entity.StoreBillSequence;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreBillSequenceRepository extends JpaRepository<StoreBillSequence, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select sequence from StoreBillSequence sequence where sequence.storeId = :storeId")
    Optional<StoreBillSequence> findByStoreIdForUpdate(@Param("storeId") Long storeId);
}
