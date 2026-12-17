package com.lnct.pharmacy.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

import com.lnct.pharmacy.dto.SaleRequest;
import com.lnct.pharmacy.dto.SaleResponse;
import com.lnct.pharmacy.entity.Batch;
import com.lnct.pharmacy.entity.Medicine;
import com.lnct.pharmacy.exception.*;
import com.lnct.pharmacy.repository.*;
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
class SaleServiceTest {

    @Mock SaleRepository saleRepo;
    @Mock MedicineRepository medicineRepo;
    @Mock BatchRepository batchRepo;
    @Mock AuditService audit;
    @InjectMocks SaleService service;

    private final LocalDate today = LocalDate.now();
    private Medicine med;

    @BeforeEach
    void setUp() {
        med = new Medicine();
        med.setId(1L);
        med.setName("Amoxicillin");
        med.setPrice(new BigDecimal("8.00"));
        when(medicineRepo.findById(1L)).thenReturn(Optional.of(med));
        when(saleRepo.countBySaleTimeBetween(any(), any())).thenReturn(0L);
    }

    private Batch batch(String no, int qty, LocalDate expiry) {
        Batch b = new Batch();
        b.setMedicine(med);
        b.setBatchNumber(no);
        b.setQuantity(qty);
        b.setExpiryDate(expiry);
        return b;
    }

    private SaleRequest req(int qty, String batchNo) {
        return new SaleRequest("Ravi", List.of(new SaleRequest.Item(1L, qty, batchNo)));
    }

    @Test
    void usesEarliestExpiringBatchFirstAndSplitsAcrossBatches() {
        Batch early = batch("A", 20, today.plusDays(10));
        Batch late = batch("B", 100, today.plusDays(200));
        when(batchRepo.findSellable(1L, today)).thenReturn(List.of(early, late));

        SaleResponse r = service.createSale(req(30, null), "admin");

        assertEquals(0, early.getQuantity());
        assertEquals(90, late.getQuantity());
        assertEquals(2, r.items().size());
        assertEquals("A", r.items().get(0).batchNumber());
        assertEquals(20, r.items().get(0).quantity());
        assertEquals("B", r.items().get(1).batchNumber());
        assertEquals(10, r.items().get(1).quantity());
        assertEquals(new BigDecimal("240.00"), r.totalAmount());
        verify(saleRepo).save(any());
    }

    @Test
    void billNumberHasDateAndSequence() {
        when(batchRepo.findSellable(1L, today)).thenReturn(List.of(batch("A", 10, today.plusDays(50))));
        SaleResponse r = service.createSale(req(1, null), "admin");
        assertTrue(r.billNumber().startsWith("BILL-"));
        assertTrue(r.billNumber().endsWith("-0001"));
        assertEquals("admin", r.soldBy());
    }

    @Test
    void blankCustomerBecomesWalkIn() {
        when(batchRepo.findSellable(1L, today)).thenReturn(List.of(batch("A", 10, today.plusDays(50))));
        SaleResponse r = service.createSale(new SaleRequest("  ", List.of(new SaleRequest.Item(1L, 1, null))), "admin");
        assertEquals("Walk-in", r.customerName());
    }

    @Test
    void rejectsSaleWhenOnlyExpiredStockExists() {
        when(batchRepo.findSellable(1L, today)).thenReturn(List.of());
        when(batchRepo.findExpiredWithStock(1L, today)).thenReturn(List.of(batch("OLD", 30, today.minusDays(5))));

        ExpiredMedicineException ex = assertThrows(ExpiredMedicineException.class, () -> service.createSale(req(1, null), "admin"));
        assertTrue(ex.getMessage().contains("OLD"));
        verify(saleRepo, never()).save(any());
    }

    @Test
    void rejectsExplicitlyChosenExpiredBatch() {
        Batch expired = batch("OLD", 30, today.minusDays(1));
        when(batchRepo.findByMedicineIdAndBatchNumber(1L, "OLD")).thenReturn(Optional.of(expired));

        assertThrows(ExpiredMedicineException.class, () -> service.createSale(req(1, "OLD"), "admin"));
        assertEquals(30, expired.getQuantity());
    }

    @Test
    void explicitBatchIsDeductedFromThatBatchOnly() {
        Batch chosen = batch("LATE", 50, today.plusDays(300));
        when(batchRepo.findByMedicineIdAndBatchNumber(1L, "LATE")).thenReturn(Optional.of(chosen));

        SaleResponse r = service.createSale(req(5, "LATE"), "admin");

        assertEquals(45, chosen.getQuantity());
        assertEquals("LATE", r.items().get(0).batchNumber());
        verify(batchRepo, never()).findSellable(anyLong(), any());
    }

    @Test
    void explicitBatchWithTooLittleStockIsRejected() {
        when(batchRepo.findByMedicineIdAndBatchNumber(1L, "A"))
                .thenReturn(Optional.of(batch("A", 3, today.plusDays(30))));
        assertThrows(InsufficientStockException.class, () -> service.createSale(req(5, "A"), "admin"));
    }

    @Test
    void rejectsWhenStockIsInsufficientAndNothingExpired() {
        when(batchRepo.findSellable(1L, today)).thenReturn(List.of(batch("A", 5, today.plusDays(30))));
        when(batchRepo.findExpiredWithStock(1L, today)).thenReturn(List.of());

        InsufficientStockException ex = assertThrows(InsufficientStockException.class, () -> service.createSale(req(10, null), "admin"));
        assertTrue(ex.getMessage().contains("available 5"));
    }

    @Test
    void mentionsValidUnitsWhenSomeStockIsExpiredAndRestIsShort() {
        when(batchRepo.findSellable(1L, today)).thenReturn(List.of(batch("A", 5, today.plusDays(30))));
        when(batchRepo.findExpiredWithStock(1L, today)).thenReturn(List.of(batch("OLD", 9, today.minusDays(2))));

        ExpiredMedicineException ex = assertThrows(ExpiredMedicineException.class, () -> service.createSale(req(10, null), "admin"));
        assertTrue(ex.getMessage().contains("only 5 valid units"));
    }

    @Test
    void unknownMedicineIsNotFound() {
        when(medicineRepo.findById(99L)).thenReturn(Optional.empty());
        SaleRequest r = new SaleRequest(null, List.of(new SaleRequest.Item(99L, 1, null)));
        assertThrows(ResourceNotFoundException.class, () -> service.createSale(r, "admin"));
    }

    @Test
    void unknownBatchNumberIsNotFound() {
        when(batchRepo.findByMedicineIdAndBatchNumber(1L, "NOPE")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.createSale(req(1, "NOPE"), "admin"));
    }

    @Test
    void multiLineSaleSumsAllLines() {
        Medicine other = new Medicine();
        other.setId(2L);
        other.setName("Cetirizine");
        other.setPrice(new BigDecimal("3.00"));
        Batch ob = new Batch();
        ob.setMedicine(other); ob.setBatchNumber("C1"); ob.setQuantity(50); ob.setExpiryDate(today.plusDays(100));
        when(medicineRepo.findById(2L)).thenReturn(Optional.of(other));
        when(batchRepo.findSellable(2L, today)).thenReturn(List.of(ob));
        when(batchRepo.findSellable(1L, today)).thenReturn(List.of(batch("A", 10, today.plusDays(30))));

        SaleResponse r = service.createSale(new SaleRequest(null, List.of(
                new SaleRequest.Item(1L, 2, null), new SaleRequest.Item(2L, 4, null))), "cashier");

        assertEquals(new BigDecimal("28.00"), r.totalAmount());   // 2*8 + 4*3
        assertEquals(2, r.items().size());
    }
}
