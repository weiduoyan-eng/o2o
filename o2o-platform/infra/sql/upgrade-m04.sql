-- Run once on the pre-M04 schema after backup, with writes paused.
USE o2o_platform;
ALTER TABLE t_settlement_ledger ADD COLUMN reversed_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00;
UPDATE t_settlement_ledger l
LEFT JOIN (SELECT order_no,party_type,SUM(amount) amt FROM t_profit_share_rollback
           GROUP BY order_no,party_type) r ON r.order_no=l.order_no AND r.party_type=l.party_type
SET l.reversed_amount=COALESCE(r.amt,IF(l.status='ROLLBACKED',l.amount,0)),
    l.status=IF(l.status='ROLLBACKED' AND r.amt<l.amount,'LEDGERED',l.status);
CREATE TABLE IF NOT EXISTS t_settlement_check (
  order_no VARCHAR(32) PRIMARY KEY,
  result VARCHAR(32) NOT NULL,
  checked_at DATETIME NOT NULL,
  KEY idx_check_result (result,order_no)
);
