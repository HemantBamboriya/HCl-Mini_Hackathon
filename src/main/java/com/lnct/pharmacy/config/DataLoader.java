package com.lnct.pharmacy.config;

import com.lnct.pharmacy.entity.*;
import com.lnct.pharmacy.repository.*;
import com.lnct.pharmacy.service.AuditService;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Seeds demo users and sample stock on first start (only when the tables are empty). */
@Component
public class DataLoader implements CommandLineRunner {

    private final AdminRepository adminRepo;
    private final MedicineRepository medicineRepo;
    private final BatchRepository batchRepo;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    @Autowired
    public DataLoader(AdminRepository adminRepo, MedicineRepository medicineRepo, BatchRepository batchRepo,
                      PasswordEncoder encoder, AuditService audit) {
        this.adminRepo = adminRepo;
        this.medicineRepo = medicineRepo;
        this.batchRepo = batchRepo;
        this.encoder = encoder;
        this.audit = audit;
    }

    @Override
    public void run(String... args) {
        if (adminRepo.count() == 0) {
            adminRepo.save(new Admin("admin", encoder.encode("admin123"), "ADMIN"));
            adminRepo.save(new Admin("cashier", encoder.encode("cashier123"), "CASHIER"));
        }
        if (medicineRepo.count() == 0) {
            LocalDate t = LocalDate.now();
            med("Paracetamol 500", "Analgesic", "Cipla", "Paracetamol 500mg", "8901001", "2.50", 50, "PCM-A1", 200, t.plusDays(400));
            med("Crocin Advance", "Analgesic", "GSK", "Paracetamol 500mg", "8901002", "3.00", 30, "CRO-22", 80, t.plusDays(300));
            Medicine amox = med("Amoxicillin 250", "Antibiotic", "Sun Pharma", "Amoxicillin 250mg", "8901003", "8.00", 30, "AMX-01", 20, t.plusDays(20));
            batch(amox, "AMX-02", 100, t.plusDays(300));
            med("Cetirizine 10", "Antihistamine", "Dr Reddy's", "Cetirizine 10mg", "8901004", "3.00", 20, "CTZ-01", 15, t.plusDays(60));
            med("Cough Syrup 100ml", "Cough & Cold", "Dabur", "Dextromethorphan", "8901005", "65.00", 10, "SYR-09", 30, t.minusDays(5));
            med("Metformin 500", "Antidiabetic", "USV", "Metformin 500mg", "8901006", "4.00", 40, "MET-11", 300, t.plusDays(180));
            med("Ibuprofen 400", "Analgesic", "Abbott", "Ibuprofen 400mg", "8901007", "3.50", 30, "IBU-03", 8, t.plusDays(250));
            med("ORS Sachet", "Rehydration", "FDC", "Oral Rehydration Salts", "8901008", "12.00", 25, "ORS-77", 60, t.plusDays(25));
            audit.log("SEED", "Sample medicines and users created");
        }
    }

    private Medicine med(String name, String cat, String mfr, String comp, String barcode, String price,
                         int reorder, String batchNo, int qty, LocalDate expiry) {
        Medicine m = new Medicine();
        m.setName(name); m.setCategory(cat); m.setManufacturer(mfr); m.setComposition(comp);
        m.setBarcode(barcode); m.setPrice(new BigDecimal(price)); m.setReorderLevel(reorder);
        medicineRepo.save(m);
        batch(m, batchNo, qty, expiry);
        return m;
    }

    private void batch(Medicine m, String no, int qty, LocalDate expiry) {
        Batch b = new Batch();
        b.setMedicine(m); b.setBatchNumber(no); b.setQuantity(qty); b.setExpiryDate(expiry);
        batchRepo.save(b);
    }
}
