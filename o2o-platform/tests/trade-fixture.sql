-- A completed fixture order with its share schedule already due.
INSERT INTO t_profit_share (id,share_no,order_no,merchant_id,party_type,amount,trigger_at,status,created_at) VALUES
(990001,'P3-W','O202612220000903','MCH-W','WAREHOUSE',5.98,DATEADD(HOUR,-1,CURRENT_TIMESTAMP),'PENDING',DATEADD(HOUR,-25,CURRENT_TIMESTAMP)),
(990002,'P3-M','O202612220000903','MCH-M','MARKET',1.50,DATEADD(HOUR,-1,CURRENT_TIMESTAMP),'PENDING',DATEADD(HOUR,-25,CURRENT_TIMESTAMP));
