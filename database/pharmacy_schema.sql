-- PharmaTrack: MySQL schema (Hibernate also creates this automatically with ddl-auto=update)
CREATE DATABASE IF NOT EXISTS pharmacy_db CHARACTER SET utf8mb4;
USE pharmacy_db;

CREATE TABLE IF NOT EXISTS admin (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  username  VARCHAR(255) NOT NULL UNIQUE,
  password  VARCHAR(255) NOT NULL,          -- BCrypt hash
  role      VARCHAR(255) NOT NULL           -- ADMIN | CASHIER
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS medicine (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  name           VARCHAR(255) NOT NULL,
  category       VARCHAR(255),
  manufacturer   VARCHAR(255),
  composition    VARCHAR(255),
  barcode        VARCHAR(255),
  price          DECIMAL(10,2) NOT NULL,
  reorder_level  INT NOT NULL DEFAULT 10
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS batch (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  medicine_id   BIGINT NOT NULL,
  batch_number  VARCHAR(255) NOT NULL,
  quantity      INT NOT NULL,
  expiry_date   DATE NOT NULL,
  UNIQUE KEY uk_batch_medicine (medicine_id, batch_number),
  CONSTRAINT fk_batch_medicine FOREIGN KEY (medicine_id) REFERENCES medicine(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS sale (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  bill_number    VARCHAR(255) NOT NULL UNIQUE,
  sale_time      DATETIME(6) NOT NULL,
  customer_name  VARCHAR(255),
  total_amount   DECIMAL(12,2) NOT NULL,
  sold_by        VARCHAR(255)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS sale_detail (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  sale_id      BIGINT NOT NULL,
  medicine_id  BIGINT NOT NULL,
  batch_id     BIGINT NOT NULL,
  quantity     INT NOT NULL,
  unit_price   DECIMAL(10,2) NOT NULL,
  line_total   DECIMAL(12,2) NOT NULL,
  CONSTRAINT fk_sd_sale     FOREIGN KEY (sale_id)     REFERENCES sale(id),
  CONSTRAINT fk_sd_medicine FOREIGN KEY (medicine_id) REFERENCES medicine(id),
  CONSTRAINT fk_sd_batch    FOREIGN KEY (batch_id)    REFERENCES batch(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS stock_log (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  action        VARCHAR(255) NOT NULL,
  details       VARCHAR(500),
  performed_by  VARCHAR(255),
  created_at    DATETIME(6) NOT NULL
) ENGINE=InnoDB;

-- Demo users and sample data are inserted automatically on first start by DataLoader.java
