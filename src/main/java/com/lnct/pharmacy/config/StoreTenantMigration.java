package com.lnct.pharmacy.config;

import com.lnct.pharmacy.entity.*;
import com.lnct.pharmacy.repository.*;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Assigns existing pre-tenant records to one legacy store after Hibernate adds store_id columns. */
@Component
@Order(0)
public class StoreTenantMigration implements CommandLineRunner {
    private final StoreRepository stores;
    private final AdminRepository admins;
    private final MedicineRepository medicines;
    private final BatchRepository batches;
    private final SaleRepository sales;
    private final StockLogRepository logs;

    public StoreTenantMigration(StoreRepository stores, AdminRepository admins, MedicineRepository medicines,
                                BatchRepository batches, SaleRepository sales, StockLogRepository logs) {
        this.stores=stores; this.admins=admins; this.medicines=medicines; this.batches=batches; this.sales=sales; this.logs=logs;
    }

    @Override @Transactional
    public void run(String... args) {
        List<Admin> oldAdmins=admins.findAll().stream().filter(a->a.getStore()==null).toList();
        List<Medicine> oldMedicines=medicines.findAll().stream().filter(m->m.getStore()==null).toList();
        List<Sale> oldSales=sales.findAll().stream().filter(s->s.getStore()==null).toList();
        List<StockLog> oldLogs=logs.findAll().stream().filter(l->l.getStore()==null).toList();
        if(!oldAdmins.isEmpty()||!oldMedicines.isEmpty()||!oldSales.isEmpty()||!oldLogs.isEmpty()){
            Store legacy=stores.save(new Store("Imported legacy store " + UUID.randomUUID()));
            oldAdmins.forEach(a->a.setStore(legacy));
            oldMedicines.forEach(m->m.setStore(legacy));
            for(Batch batch:batches.findAll())if(batch.getStore()==null)batch.setStore(batch.getMedicine().getStore());
            oldSales.forEach(s->{s.setStore(legacy);s.getDetails().forEach(d->d.setStore(legacy));});
            oldLogs.forEach(l->l.setStore(legacy));
        }
        // Existing non-admin accounts retain their login, but now have the single supported role.
        admins.findAll().forEach(a->{if(!"ADMIN".equals(a.getRole()))a.setRole("ADMIN");});
        admins.flush();
        medicines.flush();
        batches.flush();
        sales.flush();
        logs.flush();
    }
}
