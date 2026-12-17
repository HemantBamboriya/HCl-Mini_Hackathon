package com.lnct.pharmacy.service;

import com.lnct.pharmacy.dto.SaleRequest;
import com.lnct.pharmacy.dto.SaleResponse;
import com.lnct.pharmacy.entity.*;
import com.lnct.pharmacy.exception.*;
import com.lnct.pharmacy.repository.*;
import com.lnct.pharmacy.security.StoreContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SaleService {

    private final SaleRepository saleRepo;
    private final MedicineRepository medicineRepo;
    private final BatchRepository batchRepo;
    private final AuditService audit;
    private final StoreContext storeContext;
    private final StoreRepository storeRepo;
    private final StoreBillSequenceRepository billSequences;

    public SaleService(SaleRepository saleRepo, MedicineRepository medicineRepo,
                       BatchRepository batchRepo, AuditService audit) {
        this(saleRepo, medicineRepo, batchRepo, audit, null, null, null);
    }

    @Autowired
    public SaleService(SaleRepository saleRepo, MedicineRepository medicineRepo,
                       BatchRepository batchRepo, AuditService audit, StoreContext storeContext,
                       StoreRepository storeRepo, StoreBillSequenceRepository billSequences) {
        this.saleRepo = saleRepo;
        this.medicineRepo = medicineRepo;
        this.batchRepo = batchRepo;
        this.audit = audit;
        this.storeContext = storeContext;
        this.storeRepo = storeRepo;
        this.billSequences = billSequences;
    }

    /**
     * Records a sale. Stock is deducted automatically using FEFO (first-expiry-first-out):
     * the batch expiring soonest is used first and a line may be split over several batches.
     * Expired batches are never sold. The whole sale is one transaction: any failure rolls everything back.
     */
    @Transactional
    public SaleResponse createSale(SaleRequest req, String username) {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        Sale sale = new Sale();
        sale.setSaleTime(now);
        sale.setSoldBy(username);
        Long storeId = storeId();
        if (storeId == null) throw new BusinessException("A signed-in medical store is required to complete a sale.");
        if (storeRepo == null || billSequences == null)
            throw new IllegalStateException("Persistent bill sequencing is not configured.");
        Store lockedStore = storeRepo.findByIdForUpdate(storeId)
                .orElseThrow(() -> new ResourceNotFoundException("Medical store " + storeId + " not found"));
        sale.setStore(lockedStore);
        sale.setCustomerName(req.customerName() == null || req.customerName().isBlank() ? "Walk-in" : req.customerName().trim());
        sale.setBillNumber(nextBillNumber(storeId));

        BigDecimal total = BigDecimal.ZERO;
        for (SaleRequest.Item item : req.items()) {
            Medicine med = (storeId == null ? medicineRepo.findById(item.medicineId()) : medicineRepo.findByIdAndStoreId(item.medicineId(), storeId))
                    .orElseThrow(() -> new ResourceNotFoundException("Medicine " + item.medicineId() + " not found"));
            int remaining = item.quantity();

            if (item.batchNumber() != null && !item.batchNumber().isBlank()) {
                Batch b = (storeId == null ? batchRepo.findByMedicineIdAndBatchNumber(med.getId(), item.batchNumber().trim())
                        : batchRepo.findByMedicineAndBatchInStore(med.getId(), storeId, item.batchNumber().trim()))
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Batch " + item.batchNumber() + " not found for " + med.getName()));
                ensureNotExpired(b, today);
                if (b.getQuantity() < remaining)
                    throw new InsufficientStockException("Batch " + b.getBatchNumber() + " of " + med.getName()
                            + " has only " + b.getQuantity() + " units");
                total = total.add(take(sale, med, b, remaining));
                continue;
            }

            List<Batch> sellable = storeId == null ? batchRepo.findSellable(med.getId(), today)
                    : batchRepo.findSellableInStore(med.getId(), storeId, today);
            int available = sellable.stream().mapToInt(Batch::getQuantity).sum();
            if (available < remaining) {
                List<Batch> expired = storeId == null ? batchRepo.findExpiredWithStock(med.getId(), today)
                        : batchRepo.findExpiredWithStockInStore(med.getId(), storeId, today);
                if (!expired.isEmpty()) {
                    Batch e = expired.get(0);
                    String why = available == 0 ? "" : " (only " + available + " valid units available)";
                    throw new ExpiredMedicineException("Cannot sell " + med.getName() + ": batch " + e.getBatchNumber()
                            + " expired on " + e.getExpiryDate() + why);
                }
                throw new InsufficientStockException("Insufficient stock for " + med.getName()
                        + ": requested " + remaining + ", available " + available);
            }
            for (Batch b : sellable) {
                if (remaining == 0) break;
                int n = Math.min(remaining, b.getQuantity());
                total = total.add(take(sale, med, b, n));
                remaining -= n;
            }
        }
        sale.setTotalAmount(total);
        saleRepo.save(sale);
        audit.log("SALE", sale.getBillNumber() + " total " + total + " by " + username);
        int adjustedUnits = sale.getDetails().stream().mapToInt(SaleDetail::getQuantity).sum();
        audit.log("STOCK_ADJUSTED", "Deducted " + adjustedUnits + " unit(s) for " + sale.getBillNumber());
        return SaleResponse.from(sale);
    }

    @Transactional(readOnly = true)
    public SaleResponse get(Long id) {
        Long storeId = storeId();
        return SaleResponse.from((storeId == null ? saleRepo.findById(id) : saleRepo.findByIdAndStoreId(id, storeId))
                .orElseThrow(() -> new ResourceNotFoundException("Sale " + id + " not found")));
    }

    @Transactional(readOnly = true)
    public List<SaleResponse> forDate(LocalDate date) {
        Long storeId = storeId();
        return (storeId == null ? saleRepo.findBySaleTimeBetweenOrderBySaleTimeDesc(date.atStartOfDay(), date.plusDays(1).atStartOfDay())
                : saleRepo.findByStoreIdAndSaleTimeBetweenOrderBySaleTimeDesc(storeId, date.atStartOfDay(), date.plusDays(1).atStartOfDay()))
                .stream().map(SaleResponse::from).toList();
    }

    private void ensureNotExpired(Batch b, LocalDate today) {
        if (b.getExpiryDate().isBefore(today))
            throw new ExpiredMedicineException("Batch " + b.getBatchNumber() + " of "
                    + b.getMedicine().getName() + " expired on " + b.getExpiryDate() + " and cannot be sold");
    }

    /** Deducts qty from batch, adds a bill line, returns the line total. */
    private BigDecimal take(Sale sale, Medicine med, Batch b, int qty) {
        b.setQuantity(b.getQuantity() - qty);
        SaleDetail d = new SaleDetail();
        d.setMedicine(med);
        d.setBatch(b);
        d.setQuantity(qty);
        d.setUnitPrice(med.getPrice());
        d.setLineTotal(med.getPrice().multiply(BigDecimal.valueOf(qty)));
        d.setStore(sale.getStore());
        sale.addDetail(d);
        return d.getLineTotal();
    }

    private String nextBillNumber(Long storeId) {
        // The parent store lock serializes first-use initialization as well as all later increments.
        StoreBillSequence sequence = billSequences.findByStoreIdForUpdate(storeId).orElseGet(() -> {
            long previous = saleRepo.findBillNumbersByStoreId(storeId).stream()
                    .mapToLong(this::sequenceFromExistingNumber)
                    .max().orElse(0L);
            return billSequences.saveAndFlush(new StoreBillSequence(storeId, previous));
        });
        long next = Math.addExact(sequence.getLastSequence(), 1L);
        sequence.setLastSequence(next);
        return "BILL-" + storeId + "-" + String.format("%06d", next);
    }

    private long sequenceFromExistingNumber(String billNumber) {
        // Legacy bills used BILL-yyyyMMdd-####; seed from their trailing sequence rather than reset blindly.
        int separator = billNumber.lastIndexOf('-');
        if (separator < 0) return 0L;
        String suffix = billNumber.substring(separator + 1);
        if (!Pattern.matches("\\d+", suffix)) return 0L;
        try {
            return Long.parseLong(suffix);
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private Long storeId() {
        return storeContext == null ? null : storeContext.currentStoreIdOrNull();
    }
}
