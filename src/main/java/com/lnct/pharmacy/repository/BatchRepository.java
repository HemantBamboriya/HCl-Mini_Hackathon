package com.lnct.pharmacy.repository;

import com.lnct.pharmacy.entity.Batch;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface BatchRepository extends JpaRepository<Batch, Long> {

    Optional<Batch> findByMedicineIdAndBatchNumber(Long medicineId, String batchNumber);

    @Query("select b from Batch b where b.medicine.id=:mid and b.medicine.store.id=:storeId and b.batchNumber=:number")
    Optional<Batch> findByMedicineAndBatchInStore(@Param("mid") Long medicineId, @Param("storeId") Long storeId, @Param("number") String batchNumber);

    @Query("select b from Batch b join fetch b.medicine")
    List<Batch> findAllWithMedicine();

    @Query("select b from Batch b join fetch b.medicine where b.medicine.store.id=:storeId")
    List<Batch> findAllWithMedicineInStore(@Param("storeId") Long storeId);

    @Query("select b from Batch b join fetch b.medicine where b.medicine.id = :mid order by b.expiryDate")
    List<Batch> findByMedicine(@Param("mid") Long medicineId);

    @Query("select b from Batch b join fetch b.medicine where b.medicine.id=:mid and b.medicine.store.id=:storeId order by b.expiryDate")
    List<Batch> findByMedicineInStore(@Param("mid") Long medicineId, @Param("storeId") Long storeId);

    /** Sellable batches, earliest expiry first (FEFO). */
    @Query("select b from Batch b where b.medicine.id = :mid and b.quantity > 0 "
         + "and b.expiryDate >= :today order by b.expiryDate asc, b.id asc")
    List<Batch> findSellable(@Param("mid") Long medicineId, @Param("today") LocalDate today);

    @Query("select b from Batch b where b.medicine.id=:mid and b.medicine.store.id=:storeId and b.quantity>0 and b.expiryDate>=:today order by b.expiryDate asc,b.id asc")
    List<Batch> findSellableInStore(@Param("mid") Long medicineId, @Param("storeId") Long storeId, @Param("today") LocalDate today);

    @Query("select b from Batch b where b.medicine.id = :mid and b.quantity > 0 "
         + "and b.expiryDate < :today order by b.expiryDate asc")
    List<Batch> findExpiredWithStock(@Param("mid") Long medicineId, @Param("today") LocalDate today);

    @Query("select b from Batch b where b.medicine.id=:mid and b.medicine.store.id=:storeId and b.quantity>0 and b.expiryDate<:today order by b.expiryDate asc")
    List<Batch> findExpiredWithStockInStore(@Param("mid") Long medicineId, @Param("storeId") Long storeId, @Param("today") LocalDate today);

    @Query("select b from Batch b join fetch b.medicine where b.quantity > 0 "
         + "and b.expiryDate between :from and :to order by b.expiryDate")
    List<Batch> findExpiringBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select b from Batch b join fetch b.medicine where b.medicine.store.id=:storeId and b.quantity>0 and b.expiryDate between :from and :to order by b.expiryDate")
    List<Batch> findExpiringBetweenInStore(@Param("storeId") Long storeId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select b from Batch b join fetch b.medicine where b.quantity > 0 "
         + "and b.expiryDate < :today order by b.expiryDate")
    List<Batch> findExpired(@Param("today") LocalDate today);

    @Query("select b from Batch b join fetch b.medicine where b.medicine.store.id=:storeId and b.quantity>0 and b.expiryDate<:today order by b.expiryDate")
    List<Batch> findExpiredInStore(@Param("storeId") Long storeId, @Param("today") LocalDate today);
}
