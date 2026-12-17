package com.lnct.pharmacy.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.lnct.pharmacy.dto.*;
import com.lnct.pharmacy.entity.Batch;
import com.lnct.pharmacy.entity.Medicine;
import com.lnct.pharmacy.exception.BusinessException;
import com.lnct.pharmacy.exception.ResourceNotFoundException;
import com.lnct.pharmacy.repository.BatchRepository;
import com.lnct.pharmacy.repository.MedicineRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StockServiceTest {

    @Mock MedicineRepository medicineRepo;
    @Mock BatchRepository batchRepo;
    @Mock AuditService audit;
    @InjectMocks StockService service;

    private final LocalDate today = LocalDate.now();
    private Medicine med;

    @BeforeEach
    void setUp() {
        med = new Medicine();
        med.setId(1L);
        med.setName("Paracetamol");
        med.setPrice(new BigDecimal("2.50"));
        med.setReorderLevel(20);
    }

    private Batch batch(int qty, LocalDate expiry) {
        Batch b = new Batch();
        b.setMedicine(med);
        b.setBatchNumber("B" + qty);
        b.setQuantity(qty);
        b.setExpiryDate(expiry);
        return b;
    }

    @Test
    void stockCountsOnlyNonExpiredBatches() {
        MedicineResponse r = service.toResponse(med, List.of(batch(50, today.plusDays(200)), batch(30, today.minusDays(1))));
        assertEquals(50, r.stock());
        assertEquals(30, r.expiredQuantity());
        assertEquals(ExpiryStatus.SAFE, r.expiryStatus());
    }

    @Test
    void nextExpiryIsEarliestSellableBatch() {
        MedicineResponse r = service.toResponse(med, List.of(batch(50, today.plusDays(200)), batch(10, today.plusDays(15))));
        assertEquals(today.plusDays(15), r.nextExpiry());
        assertEquals(ExpiryStatus.CRITICAL, r.expiryStatus());
    }

    @Test
    void onlyExpiredStockGivesExpiredStatusAndLowStock() {
        MedicineResponse r = service.toResponse(med, List.of(batch(30, today.minusDays(3))));
        assertEquals(ExpiryStatus.EXPIRED, r.expiryStatus());
        assertEquals(0, r.stock());
        assertTrue(r.lowStock());
    }

    @Test
    void noBatchesMeansNoStock() {
        assertEquals(ExpiryStatus.NO_STOCK, service.toResponse(med, List.of()).expiryStatus());
    }

    @Test
    void lowStockWhenAtOrBelowReorderLevel() {
        assertTrue(service.toResponse(med, List.of(batch(20, today.plusDays(100)))).lowStock());
        assertFalse(service.toResponse(med, List.of(batch(21, today.plusDays(100)))).lowStock());
    }

    @Test
    void emptyBatchesAreIgnored() {
        MedicineResponse r = service.toResponse(med, List.of(batch(0, today.minusDays(5)), batch(40, today.plusDays(100))));
        assertEquals(0, r.expiredQuantity());
        assertEquals(40, r.stock());
    }

    @Test
    void addBatchRejectsDuplicateBatchNumber() {
        when(medicineRepo.findById(1L)).thenReturn(Optional.of(med));
        when(batchRepo.findByMedicineIdAndBatchNumber(1L, "X1")).thenReturn(Optional.of(batch(5, today.plusDays(9))));

        assertThrows(BusinessException.class, () -> service.addBatch(1L, new BatchRequest("X1", 10, today.plusDays(100))));
        verify(batchRepo, never()).save(any());
    }

    @Test
    void addBatchSavesAndLogs() {
        when(medicineRepo.findById(1L)).thenReturn(Optional.of(med));
        when(batchRepo.findByMedicineIdAndBatchNumber(1L, "N1")).thenReturn(Optional.empty());

        BatchResponse r = service.addBatch(1L, new BatchRequest("N1", 10, today.plusDays(100)));

        assertEquals("N1", r.batchNumber());
        assertEquals(10, r.quantity());
        verify(batchRepo).save(any(Batch.class));
        verify(audit).log(eq("STOCK_ADDED"), anyString());
    }

    @Test
    void addBatchToUnknownMedicineIsNotFound() {
        when(medicineRepo.findById(9L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.addBatch(9L, new BatchRequest("N", 1, today.plusDays(1))));
    }

    @Test
    void createWithBatchRequiresExpiryDate() {
        when(medicineRepo.save(any(Medicine.class))).thenAnswer(i -> i.getArgument(0));
        MedicineRequest r = new MedicineRequest("Azi", null, null, null, null, new BigDecimal("5"), 10, "A1", 10, null);
        assertThrows(BusinessException.class, () -> service.create(r));
    }

    @Test
    void createDefaultsReorderLevelToTen() {
        when(medicineRepo.save(any(Medicine.class))).thenAnswer(i -> i.getArgument(0));
        MedicineRequest r = new MedicineRequest("Azi", null, null, null, "  ", new BigDecimal("5"), null, null, null, null);
        MedicineResponse out = service.create(r);
        assertEquals(10, out.reorderLevel());
        assertNull(out.barcode());
    }

    @Test
    void substitutesExcludeOutOfStockAlternatives() {
        med.setComposition("Paracetamol 500mg");
        Medicine inStock = new Medicine(); inStock.setId(2L); inStock.setName("Crocin"); inStock.setPrice(BigDecimal.ONE);
        Medicine empty = new Medicine(); empty.setId(3L); empty.setName("Dolo"); empty.setPrice(BigDecimal.ONE);
        when(medicineRepo.findById(1L)).thenReturn(Optional.of(med));
        when(medicineRepo.findByCompositionIgnoreCaseAndIdNot("Paracetamol 500mg", 1L)).thenReturn(List.of(inStock, empty));
        Batch b = batch(10, today.plusDays(50)); b.setMedicine(inStock);
        when(batchRepo.findByMedicine(2L)).thenReturn(List.of(b));
        when(batchRepo.findByMedicine(3L)).thenReturn(List.of());

        List<MedicineResponse> subs = service.substitutes(1L);
        assertEquals(1, subs.size());
        assertEquals("Crocin", subs.get(0).name());
    }
}
