# PharmaTrack: Smart Inventory & Medicine Expiry Management System

LNCT x HCL Mini Hackathon (17-18 Dec 2026), Problem Statement 5.

A Spring Boot web application for small pharmacies. It tracks medicine stock by batch, records sales,
deducts stock automatically, blocks expired medicines from being sold, and raises low-stock and expiry alerts.

## Tech stack
Java 17+, Spring Boot 3.5, Spring Core (IoC / DI), Spring Data JPA (Hibernate), MySQL, Spring Security,
Thymeleaf (UI), Postman (API testing), GitHub.

## Features
| Required (PDF) | Where |
|---|---|
| Admin login | Spring Security form login + HTTP Basic (roles ADMIN, CASHIER) |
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
- **Audit log** of who changed what, and **role-based access** (CASHIER can sell, cannot edit stock).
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
5. Open http://localhost:8080

Demo logins (created on first start together with sample medicines): `admin / admin123`, `cashier / cashier123`.

**No MySQL yet?** Try it with an in-memory database: `mvn spring-boot:run -Dspring-boot.run.profiles=h2`
(data is lost on restart; use MySQL for the final demo).

## Database tables
`admin`, `medicine`, `batch`, `sale`, `sale_detail`, `stock_log`  (see `database/pharmacy_schema.sql`).

## REST API
All endpoints need login (browser session, or HTTP Basic in Postman). `POST/PUT /api/medicines/**` and `/api/audit-log` are ADMIN only.

| Method | Endpoint | Description |
|---|---|---|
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

Import `postman/PharmaTrack.postman_collection.json` into Postman (Basic auth admin/admin123 is preconfigured).

## Tests
```bash
mvn test
```
43 automated tests (JUnit 5, Mockito, MockMvc). They use an in-memory H2 database, so MySQL is not needed.
- `SaleServiceTest`: FEFO batch splitting, expired-batch blocking, insufficient stock, bill numbers, totals.
- `StockServiceTest`: stock and expiry calculation, low-stock rule, duplicate batches, substitutes.
- `ExpiryStatusTest`: the 30 / 90 day colour boundaries.
- `PharmacyApiIntegrationTest`: full API with security: login, roles, sale rollback, reports, validation.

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
5. Show invoice, daily report, reorder list, audit log; log in as cashier to show restricted access.
# HCl-Mini_Hackathon
