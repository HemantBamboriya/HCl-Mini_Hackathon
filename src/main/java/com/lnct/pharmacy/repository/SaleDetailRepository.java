package com.lnct.pharmacy.repository;

import com.lnct.pharmacy.entity.SaleDetail;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface SaleDetailRepository extends JpaRepository<SaleDetail, Long> {

    /** [medicineName, totalQty, totalRevenue] ordered by quantity sold. */
    @Query("select d.medicine.name, sum(d.quantity), sum(d.lineTotal) from SaleDetail d "
         + "where d.sale.saleTime >= :from group by d.medicine.name order by sum(d.quantity) desc")
    List<Object[]> topSelling(@Param("from") LocalDateTime from);

    @Query("select d.medicine.name, sum(d.quantity), sum(d.lineTotal) from SaleDetail d "
         + "where d.sale.store.id=:storeId and d.sale.saleTime>=:from group by d.medicine.name order by sum(d.quantity) desc")
    List<Object[]> topSellingInStore(@Param("storeId") Long storeId, @Param("from") LocalDateTime from);

    /** [medicineId, totalQty] */
    @Query("select d.medicine.id, sum(d.quantity) from SaleDetail d "
         + "where d.sale.saleTime >= :from group by d.medicine.id")
    List<Object[]> soldSince(@Param("from") LocalDateTime from);

    @Query("select d.medicine.id, sum(d.quantity) from SaleDetail d "
         + "where d.sale.store.id=:storeId and d.sale.saleTime>=:from group by d.medicine.id")
    List<Object[]> soldSinceInStore(@Param("storeId") Long storeId, @Param("from") LocalDateTime from);
}
