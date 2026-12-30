USE o2o_platform;
CREATE TABLE IF NOT EXISTS t_greeting_card (
  card_id VARCHAR(36) PRIMARY KEY,
  user_id VARCHAR(64) NOT NULL,
  content VARCHAR(20) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_card_owner (user_id,created_at)
);
