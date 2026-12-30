-- Existing pre-P4 schema only. Review and back up before maintenance. DDL auto-commits.
USE o2o_platform;
ALTER TABLE t_user MODIFY id BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE t_referral MODIFY id BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE t_order MODIFY user_id VARCHAR(64) NOT NULL;

CREATE TABLE IF NOT EXISTS t_api_receipt (
  scope_id CHAR(64) CHARACTER SET ascii PRIMARY KEY,
  fingerprint CHAR(64) CHARACTER SET ascii NOT NULL,
  payload MEDIUMTEXT NULL,
  expires_at DATETIME NOT NULL,
  INDEX idx_receipt_expiry(expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
