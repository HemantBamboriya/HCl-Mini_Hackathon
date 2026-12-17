# PharmaTrack: Smart Inventory & Medicine Expiry Management System

LNCT x HCL Mini Hackathon (17-18 Dec 2026), Problem Statement 5.

A Spring Boot web application for small pharmacies. It tracks medicine stock by batch, records sales,
deducts stock automatically, blocks expired medicines from being sold, and raises low-stock and expiry alerts.
Multiple stores can register and sign in independently. Each store owner has the only role, ADMIN, and the store's inventory, sales, reports, and audit entries are isolated by store ID inside the configured MySQL database.

## Tech stack
Java 17+, Spring Boot 3.5, Spring Core (IoC / DI), Spring Data JPA (Hibernate), MySQL, Spring Security,
Thymeleaf (UI), Postman (API testing), GitHub.

## Features
| Required (PDF) | Where |
|---|---|
| Admin login | Custom Thymeleaf email/password form with Spring Security sessions and BCrypt |
| Store registration | Public register page at `/register`; email becomes the store owner's login |
| Tenant separation | Each store has its own dashboard and store-scoped inventory, batches, sales, reports, logs and accounts |
| Add / update medicine, batch number, quantity, expiry | `/api/medicines`, `/api/medicines/{id}/batches` |
| Record sales, stock auto-reduced | `POST /api/sales` (single transaction) |
| Low-stock alerts | `GET /api/medicines/low-stock` + dashboard |
| Medicines approaching expiry | `GET /api/medicines/expiring?days=90` + dashboard |
| Daily sales report | `GET /api/reports/daily-sales?date=yyyy-MM-dd` |
| Prevent selling expired medicine | `ExpiredMedicineException`, HTTP 400 with a clear message |

**Extras that make it stand out**
- **FEFO selling**: the batch that expires first is used first, and one line is split across batches automatically.
- **Colour-coded expiry**: EXPIRED (red), CRITICAL <= 30 days (orange), WARNING <= 90 days (yellow), SAFE (green).
- **Per-medicine reorder level** and an auto **reorder list** with suggested quantities (from the last 30 days of sales).
- **Dashboard** with live stats, 7-day revenue chart and value lost to expiry.
- **Printable invoice** with a bill number (`BILL-yyyyMMdd-0001`).
- **Search & filter** by name, composition, barcode and category.
- **Substitute suggestions** (same composition, in stock).
- **Scheduled expiry check** (`@Scheduled`, 08:00 daily and at start-up) written to the audit log.
- **Audit log** of who changed what; each store owner has full admin access to their own store.
- Top-selling report and CSV export of the daily report.

## Setup
1. Install JDK 17+, Maven and MySQL 8.
2. (Optional) run `database/pharmacy_schema.sql`. The app also creates the schema itself (`ddl-auto=update`).
3. Set your MySQL login, either in `src/main/resources/application.properties` or with environment variables:
   ```bash
   export DB_USER=root
   export DB_PASSWORD=your_password
   ```
4. Run:
   ```bash
   mvn spring-boot:run
   ```
5. Open http://localhost:8080 and choose **Register a new store**, or sign in to an existing store.

New MySQL installations do not create shared demo logins. The store owner registers with an email, shop name and password; this creates the store and its Admin account. Optional demo seed data is disabled by default; set `DEMO_SEED=true` only for a disposable demo database to create `admin / admin123` and sample stock.

Existing databases are upgraded by Hibernate with tenant columns. At startup, unassigned legacy accounts and pharmacy records are assigned to a generated legacy store so current data remains available to existing accounts. New registrations get their own store ID and do not see that store's inventory or sales.

For an existing MySQL database, run `database/migrations/2026-12-17-store-bill-sequences.sql` once. It initializes each store's persistent bill counter from the highest numeric suffix in its existing bill records, ensures global bill-number uniqueness, and removes the earlier tenant-scoped composite index if present. It stops if global bill-number duplicates exist and does not delete sales.

**No MySQL yet?** Try it with an in-memory database: `mvn spring-boot:run -Dspring-boot.run.profiles=h2`
(data is lost on restart; use MySQL for the final demo).


## Database tables
`admin`, `medicine`, `batch`, `sale`, `sale_detail`, `stock_log`  (see `database/pharmacy_schema.sql`).

## REST API
Protected endpoints require a signed-in session. The `/api/**` endpoints return HTTP 401 without a Basic authentication challenge; browser pages redirect to `/login`. CSRF protection applies to POST, PUT, PATCH and DELETE requests. All store accounts use the single ADMIN role, scoped to their own store.

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/register` | Register a store owner (`shopName`, `email`, `password`) |
| GET | `/api/store/current` | Current account's store name and email |
| POST | `/api/medicines` | Add medicine (optionally with first batch) |
| GET | `/api/medicines?search=&category=` | List with stock, expiry status, low-stock flag |
| GET | `/api/medicines/{id}` | One medicine |
| PUT | `/api/medicines/{id}` | Update medicine details |
| POST | `/api/medicines/{id}/batches` | Receive a new batch |
| GET | `/api/medicines/{id}/batches` | Batches of a medicine |
| GET | `/api/medicines/{id}/substitutes` | Same-composition alternatives in stock |
| GET | `/api/medicines/low-stock` | Medicines at or below reorder level |
| GET | `/api/medicines/expiring?days=90` | Batches expiring within N days |
| GET | `/api/medicines/expired` | Expired batches still holding stock |
| POST | `/api/sales` | Record a sale (FEFO, auto stock deduction) |
| GET | `/api/sales/{id}` , `/api/sales?date=` | Fetch sale(s) |
| GET | `/api/reports/daily-sales?date=` | Daily sales report |
| GET | `/api/reports/dashboard` | Dashboard numbers + 7-day trend |
| GET | `/api/reports/top-selling?days=30` | Top sellers |
| GET | `/api/reports/reorder-list` | Suggested purchase quantities |
| GET | `/api/audit-log` | Audit trail (ADMIN) |

Example sale:
```json
POST /api/sales
{ "customerName": "Ravi", "items": [ { "medicineId": 1, "quantity": 5 }, { "medicineId": 3, "quantity": 30 } ] }
```
Optional `"batchNumber"` per item to force a batch. An expired batch returns HTTP 400:
`Batch SYR-09 of Cough Syrup 100ml expired on 2026-12-12 and cannot be sold`.

Import `postman/PharmaTrack.postman_collection.json` into Postman. Set the `email` and `password` collection variables, then run requests in order: the collection fetches a CSRF token, registers the store, fetches the login page, signs in, and uses Postman's session cookie jar for protected requests. The final request logs out and clears the session.

## Tests
```bash
mvn test
```
43 automated tests (JUnit 5, Mockito, MockMvc). They use an in-memory H2 database, so MySQL is not needed.
- `SaleServiceTest`: FEFO batch splitting, expired-batch blocking, insufficient stock, bill numbers, totals.
- `StockServiceTest`: stock and expiry calculation, low-stock rule, duplicate batches, substitutes.
- `ExpiryStatusTest`: the 30 / 90 day colour boundaries.
- `PharmacyApiIntegrationTest`: session login/logout, two-store isolation, CSRF, cache headers, unauthenticated redirects/401s, sale rollback, reports and validation.

## Project structure
```
entity/      JPA entities (Medicine, Batch, Sale, SaleDetail, Admin, StockLog)
repository/  Spring Data JPA repositories
service/     business logic (StockService, SaleService, ReportService, ExpiryScheduler, AuditService)
controller/  REST controllers + Thymeleaf page controller
dto/         request/response records
exception/   custom exceptions + global handler
config/      SecurityConfig, DataLoader
```

## Demo script (suggested)
1. Log in as admin, show the dashboard (low stock, expiring, expired).
2. Add a medicine with a batch, then receive a second batch for it.
3. Sell 30 Amoxicillin: the near-expiry batch AMX-01 is used first, then AMX-02 (FEFO).
4. Try to sell Cough Syrup: blocked because the batch is expired.
5. Show invoice, daily report, reorder list, and the store-scoped audit log.
# HCl-Mini_Hackathon
