-- Apply once to an existing MySQL schema. Resolve duplicate ledger entries before running.
USE o2o_platform;
ALTER TABLE t_settlement_ledger
  ADD UNIQUE KEY uk_ledger_order_party (order_no, party_type);
