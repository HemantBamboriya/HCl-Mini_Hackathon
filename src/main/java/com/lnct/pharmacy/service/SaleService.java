package com.lnct.pharmacy.service;

import com.lnct.pharmacy.dto.SaleRequest;
import com.lnct.pharmacy.dto.SaleResponse;
import com.lnct.pharmacy.entity.*;
import com.lnct.pharmacy.exception.*;
import com.lnct.pharmacy.repository.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SaleService {

    private final SaleRepository saleRepo;
    private final MedicineRepository medicineRepo;
    private final BatchRepository batchRepo;
    private final AuditService audit;

    @Autowired
    public SaleService(SaleRepository saleRepo, MedicineRepository medicineRepo,
                       BatchRepository batchRepo, AuditService audit) {
        this.saleRepo = saleRepo;
        this.medicineRepo = medicineRepo;
        this.batchRepo = batchRepo;
        this.audit = audit;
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
        sale.setCustomerName(req.customerName() == null || req.customerName().isBlank() ? "Walk-in" : req.customerName().trim());
        sale.setBillNumber(nextBillNumber(now));

        BigDecimal total = BigDecimal.ZERO;
        for (SaleRequest.Item item : req.items()) {
            Medicine med = medicineRepo.findById(item.medicineId())
                    .orElseThrow(() -> new ResourceNotFoundException("Medicine " + item.medicineId() + " not found"));
            int remaining = item.quantity();

            if (item.batchNumber() != null && !item.batchNumber().isBlank()) {
                Batch b = batchRepo.findByMedicineIdAndBatchNumber(med.getId(), item.batchNumber().trim())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Batch " + item.batchNumber() + " not found for " + med.getName()));
                ensureNotExpired(b, today);
                if (b.getQuantity() < remaining)
                    throw new InsufficientStockException("Batch " + b.getBatchNumber() + " of " + med.getName()
                            + " has only " + b.getQuantity() + " units");
                total = total.add(take(sale, med, b, remaining));
                continue;
            }

            List<Batch> sellable = batchRepo.findSellable(med.getId(), today);
            int available = sellable.stream().mapToInt(Batch::getQuantity).sum();
            if (available < remaining) {
                List<Batch> expired = batchRepo.findExpiredWithStock(med.getId(), today);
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
        return SaleResponse.from(sale);
    }

    @Transactional(readOnly = true)
    public SaleResponse get(Long id) {
        return SaleResponse.from(saleRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sale " + id + " not found")));
    }

    @Transactional(readOnly = true)
    public List<SaleResponse> forDate(LocalDate date) {
        return saleRepo.findBySaleTimeBetweenOrderBySaleTimeDesc(date.atStartOfDay(), date.plusDays(1).atStartOfDay())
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
        sale.addDetail(d);
        return d.getLineTotal();
    }

    private String nextBillNumber(LocalDateTime now) {
        LocalDate d = now.toLocalDate();
        long n = saleRepo.countBySaleTimeBetween(d.atStartOfDay(), d.plusDays(1).atStartOfDay()) + 1;
        return "BILL-" + d.format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + String.format("%04d", n);
    }
}
