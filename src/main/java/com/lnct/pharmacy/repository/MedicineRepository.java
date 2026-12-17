package com.lnct.pharmacy.repository;

import com.lnct.pharmacy.entity.Medicine;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface MedicineRepository extends JpaRepository<Medicine, Long> {

    @Query("select m from Medicine m where "
         + "(:q = '' or lower(m.name) like lower(concat('%', :q, '%')) "
         + "   or lower(m.composition) like lower(concat('%', :q, '%')) or m.barcode = :q) "
         + "and (:category = '' or m.category = :category) order by m.name")
    List<Medicine> search(@Param("q") String q, @Param("category") String category);

    @Query("select m from Medicine m where m.store.id = :storeId and "
         + "(:q = '' or lower(m.name) like lower(concat('%', :q, '%')) "
         + "or lower(m.composition) like lower(concat('%', :q, '%')) or m.barcode = :q) "
         + "and (:category = '' or m.category = :category) order by m.name")
    List<Medicine> searchInStore(@Param("storeId") Long storeId, @Param("q") String q, @Param("category") String category);

    List<Medicine> findByCompositionIgnoreCaseAndIdNot(String composition, Long id);
    List<Medicine> findByCompositionIgnoreCaseAndIdNotAndStoreId(String composition, Long id, Long storeId);
    long countByStoreId(Long storeId);
    java.util.Optional<Medicine> findByIdAndStoreId(Long id, Long storeId);
}
