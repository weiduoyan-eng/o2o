"""Validate the delivery SQL in the same empty MySQL instance used for full HTTP acceptance."""
from pathlib import Path
import re


def verify_database(query):
    ddl = Path("infra/sql/schema.sql").read_text(encoding="utf8")
    tables = set(re.findall(r"CREATE TABLE IF NOT EXISTS (t_\w+)", ddl))
    actual = set(query("SELECT table_name FROM information_schema.tables "
                       "WHERE table_schema=DATABASE() AND table_type='BASE TABLE'").splitlines())
    assert actual == tables, sorted(actual ^ tables)
    assert int(query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() "
                     "AND (engine<>'InnoDB' OR table_collation NOT LIKE 'utf8mb4%')")) == 0
    for table, expected in {
        "t_warehouse":3, "t_product":6, "t_sku":6,"t_inventory":9,
        "t_order":6, "t_delivery":3, "t_settlement_ledger":6,
    }.items():
        assert int(query(f"SELECT COUNT(*) FROM {table}")) == expected, table
    for child,column,parent,key in (
        ("t_delivery","order_no","t_order","order_no"),
        ("t_order_status_log","order_no","t_order","order_no"),
        ("t_order_item","order_no","t_order","order_no"),
        ("t_order_snapshot","order_no","t_order","order_no"),
        ("t_payment","order_no","t_order","order_no"),
        ("t_refund","order_no","t_order","order_no"),
        ("t_profit_share","order_no","t_order","order_no"),
        ("t_settlement_ledger","order_no","t_order","order_no"),
        ("t_inventory","sku_id","t_sku","sku_id"),
        ("t_inventory","warehouse_id","t_warehouse","id"),
        ("t_referral","user_id","t_user","id"),
    ):
        count=query(f"SELECT COUNT(*) FROM {child} c LEFT JOIN {parent} p ON c.{column}=p.{key} WHERE p.{key} IS NULL")
        assert count=="0", (child,column,count)
    assert query("SELECT COUNT(*) FROM (SELECT l.order_no FROM t_settlement_ledger l "
                 "JOIN t_order o ON o.order_no=l.order_no GROUP BY l.order_no "
                 "HAVING COUNT(*)<>3 OR SUM(l.amount)<>MAX(o.pay_amount)) invalid")=="0"
    uniques=set(query("SELECT CONCAT(table_name,'.',index_name) FROM information_schema.statistics "
                     "WHERE table_schema=DATABASE() AND non_unique=0").splitlines())
    assert {f"t_{table}.PRIMARY" for table in ("order","referral","inventory","callback_log")} <= uniques
    assert {"t_referral.uk_user","t_settlement_ledger.uk_ledger_order_party","t_callback_log.uk_callback_idem"} <= uniques
    print(f"PASS database bootstrap: {len(tables)} tables, 6 linked demo orders and uniqueness checks",flush=True)
