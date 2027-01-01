USE o2o_platform;
CREATE TABLE IF NOT EXISTS t_secondary_merchant (
  party_id VARCHAR(64) PRIMARY KEY,
  application_ref VARCHAR(64) NOT NULL UNIQUE,
  merchant_id VARCHAR(64) NULL UNIQUE,
  status VARCHAR(16) NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
