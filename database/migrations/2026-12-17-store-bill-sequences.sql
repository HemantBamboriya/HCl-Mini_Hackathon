-- Run once against the PharmaTrack MySQL database. This preserves all sale rows and bill numbers.
-- It creates/initializes persistent per-store sequences, restores global bill uniqueness, and
-- removes the older store-scoped composite bill index if that earlier migration was applied.
USE pharmacy_db;

DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_store_bill_sequences$$
CREATE PROCEDURE migrate_store_bill_sequences()
BEGIN
  DECLARE duplicate_count BIGINT DEFAULT 0;
  DECLARE global_unique_exists BIGINT DEFAULT 0;
  DECLARE scoped_unique_exists BIGINT DEFAULT 0;

  CREATE TABLE IF NOT EXISTS store_bill_sequence (
    store_id BIGINT NOT NULL PRIMARY KEY,
    last_sequence BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_store_bill_sequence_store FOREIGN KEY (store_id) REFERENCES pharmacy_store(id)
  ) ENGINE=InnoDB;

  -- Seed from the highest numeric bill suffix already recorded for each store. This also
  -- carries forward the suffix used by legacy BILL-yyyyMMdd-#### bills.
  INSERT INTO store_bill_sequence (store_id, last_sequence)
  SELECT st.id,
         COALESCE(MAX(CAST(SUBSTRING_INDEX(s.bill_number, '-', -1) AS UNSIGNED)), 0)
  FROM pharmacy_store st
  LEFT JOIN sale s ON s.store_id = st.id
    AND s.bill_number REGEXP '-[0-9]+$'
  GROUP BY st.id
  ON DUPLICATE KEY UPDATE last_sequence = GREATEST(last_sequence, VALUES(last_sequence));

  SELECT COUNT(*) INTO duplicate_count
  FROM (
    SELECT bill_number FROM sale GROUP BY bill_number HAVING COUNT(*) > 1
  ) duplicate_bills;

  IF duplicate_count > 0 THEN
    SIGNAL SQLSTATE '45000'
      SET MESSAGE_TEXT = 'Migration stopped: duplicate bill numbers exist globally. Resolve without deleting sales, then rerun.';
  END IF;

  SELECT COUNT(*) INTO global_unique_exists
  FROM (
    SELECT INDEX_NAME, GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS indexed_columns,
           MAX(NON_UNIQUE) AS non_unique
    FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sale'
    GROUP BY INDEX_NAME
  ) sale_indexes
  WHERE indexed_columns = 'bill_number' AND non_unique = 0;

  IF global_unique_exists = 0 THEN
    ALTER TABLE sale ADD UNIQUE INDEX uk_sale_bill_number_global (bill_number);
  END IF;

  SELECT COUNT(*) INTO scoped_unique_exists
  FROM INFORMATION_SCHEMA.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sale'
    AND INDEX_NAME = 'uk_sale_store_bill_number';

  IF scoped_unique_exists > 0 THEN
    ALTER TABLE sale DROP INDEX uk_sale_store_bill_number;
  END IF;
END$$

CALL migrate_store_bill_sequences()$$
DROP PROCEDURE migrate_store_bill_sequences$$
DELIMITER ;


