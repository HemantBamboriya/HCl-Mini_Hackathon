package com.lnct.pharmacy.service;

import com.lnct.pharmacy.dto.*;
import com.lnct.pharmacy.entity.Batch;
import com.lnct.pharmacy.entity.Medicine;
import com.lnct.pharmacy.entity.Store;
import com.lnct.pharmacy.exception.BusinessException;
import com.lnct.pharmacy.exception.ResourceNotFoundException;
import com.lnct.pharmacy.repository.BatchRepository;
import com.lnct.pharmacy.repository.MedicineRepository;
import com.lnct.pharmacy.security.StoreContext;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Medicine master data + batch (stock) management + alert queries. */
@Service
public class StockService {

    private final MedicineRepository medicineRepo;
    private final BatchRepository batchRepo;
    private final AuditService audit;
    private final StoreContext storeContext;

    public StockService(MedicineRepository medicineRepo, BatchRepository batchRepo, AuditService audit) {
        this(medicineRepo, batchRepo, audit, null);
    }

    @Autowired
    public StockService(MedicineRepository medicineRepo, BatchRepository batchRepo, AuditService audit, StoreContext storeContext) {
        this.medicineRepo = medicineRepo;
        this.batchRepo = batchRepo;
        this.audit = audit;
        this.storeContext = storeContext;
    }

    @Transactional
    public MedicineResponse create(MedicineRequest r) {
        Medicine m = new Medicine();
        m.setStore(storeContext == null ? null : storeContext.currentStoreOrNull());
        apply(m, r);
        medicineRepo.save(m);
        audit.log("MEDICINE_ADDED", m.getName() + " (id " + m.getId() + ")");
        if (r.batchNumber() != null && !r.batchNumber().isBlank() && r.quantity() != null && r.quantity() > 0) {
            if (r.expiryDate() == null) throw new BusinessException("expiryDate is required when adding a batch");
            saveBatch(m, new BatchRequest(r.batchNumber(), r.quantity(), r.expiryDate()));
        }
        return toResponse(m, batchesFor(m.getId()));
    }

    @Transactional
    public MedicineResponse update(Long id, MedicineRequest r) {
        Medicine m = find(id);
        apply(m, r);
        audit.log("MEDICINE_UPDATED", m.getName() + " (id " + id + ")");
        return toResponse(m, batchesFor(id));
    }

    @Transactional
    public BatchResponse addBatch(Long medicineId, BatchRequest r) {
        return BatchResponse.from(saveBatch(find(medicineId), r));
    }

    private Batch saveBatch(Medicine m, BatchRequest r) {
        if (batchRepo.findByMedicineIdAndBatchNumber(m.getId(), r.batchNumber()).isPresent())
            throw new BusinessException("Batch " + r.batchNumber() + " already exists for " + m.getName());
        Batch b = new Batch();
        b.setMedicine(m);
        b.setStore(m.getStore());
        b.setBatchNumber(r.batchNumber());
        b.setQuantity(r.quantity());
        b.setExpiryDate(r.expiryDate());
        batchRepo.save(b);
        audit.log("STOCK_ADDED", r.quantity() + " x " + m.getName() + " batch " + r.batchNumber()
                + " (exp " + r.expiryDate() + ")");
        return b;
    }

    @Transactional(readOnly = true)
    public MedicineResponse get(Long id) {
        return toResponse(find(id), batchesFor(id));
    }

    @Transactional(readOnly = true)
    public List<MedicineResponse> list(String q, String category) {
        Long storeId = storeId();
        List<Batch> stock = storeId == null ? batchRepo.findAllWithMedicine()
                : batchRepo.findAllWithMedicineInStore(storeId);
        Map<Long, List<Batch>> byMedicine = stock.stream()
                .collect(Collectors.groupingBy(b -> b.getMedicine().getId()));
        List<Medicine> records = storeId == null ? medicineRepo.search(nz(q), nz(category))
                : medicineRepo.searchInStore(storeId, nz(q), nz(category));
        return records.stream()
                .map(m -> toResponse(m, byMedicine.getOrDefault(m.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MedicineResponse> lowStock() {
        return list(null, null).stream().filter(MedicineResponse::lowStock).toList();
    }

    @Transactional(readOnly = true)
    public List<BatchResponse> expiring(int days) {
        LocalDate today = LocalDate.now();
        Long storeId=storeId();
        List<Batch> rows=storeId==null?batchRepo.findExpiringBetween(today,today.plusDays(days)):
                batchRepo.findExpiringBetweenInStore(storeId,today,today.plusDays(days));
        return rows.stream().map(BatchResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<BatchResponse> expired() {
        Long storeId=storeId();
        List<Batch> rows=storeId==null?batchRepo.findExpired(LocalDate.now()):batchRepo.findExpiredInStore(storeId,LocalDate.now());
        return rows.stream().map(BatchResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<BatchResponse> batches(Long medicineId) {
        find(medicineId);
        return batchesFor(medicineId).stream().map(BatchResponse::from).toList();
    }

    /** Same composition, different brand, currently in stock. */
    @Transactional(readOnly = true)
    public List<MedicineResponse> substitutes(Long id) {
        Medicine m = find(id);
        if (m.getComposition() == null || m.getComposition().isBlank()) return List.of();
        Long storeId=storeId();
        List<Medicine> alternatives=storeId==null?medicineRepo.findByCompositionIgnoreCaseAndIdNot(m.getComposition(),id):
                medicineRepo.findByCompositionIgnoreCaseAndIdNotAndStoreId(m.getComposition(),id,storeId);
        return alternatives.stream()
                .map(s -> toResponse(s, batchesFor(s.getId())))
                .filter(s -> s.stock() > 0).toList();
    }

    public MedicineResponse toResponse(Medicine m, List<Batch> batches) {
        LocalDate today = LocalDate.now();
        int sellable = 0, expired = 0;
        LocalDate next = null;
        for (Batch b : batches) {
            if (b.getQuantity() <= 0) continue;
            if (b.getExpiryDate().isBefore(today)) {
                expired += b.getQuantity();
            } else {
                sellable += b.getQuantity();
                if (next == null || b.getExpiryDate().isBefore(next)) next = b.getExpiryDate();
            }
        }
        ExpiryStatus status = next != null ? ExpiryStatus.of(next, today)
                : (expired > 0 ? ExpiryStatus.EXPIRED : ExpiryStatus.NO_STOCK);
        return new MedicineResponse(m.getId(), m.getName(), m.getCategory(), m.getManufacturer(),
                m.getComposition(), m.getBarcode(), m.getPrice(), m.getReorderLevel(),
                sellable, expired, next, status, sellable <= m.getReorderLevel());
    }

    private void apply(Medicine m, MedicineRequest r) {
        m.setName(r.name().trim());
        m.setCategory(r.category());
        m.setManufacturer(r.manufacturer());
        m.setComposition(r.composition());
        m.setBarcode(r.barcode() == null || r.barcode().isBlank() ? null : r.barcode().trim());
        m.setPrice(r.price());
        m.setReorderLevel(r.reorderLevel() == null ? 10 : r.reorderLevel());
    }

    private Medicine find(Long id) {
        Long storeId=storeId();
        return (storeId==null?medicineRepo.findById(id):medicineRepo.findByIdAndStoreId(id,storeId))
                .orElseThrow(() -> new ResourceNotFoundException("Medicine " + id + " not found"));
    }

    private List<Batch> batchesFor(Long medicineId){Long storeId=storeId();return storeId==null?batchRepo.findByMedicine(medicineId):batchRepo.findByMedicineInStore(medicineId,storeId);}
    private Long storeId(){return storeContext==null?null:storeContext.currentStoreIdOrNull();}

    private static String nz(String s) { return s == null ? "" : s.trim(); }
}
