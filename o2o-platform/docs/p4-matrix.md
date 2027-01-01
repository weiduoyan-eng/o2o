# P4 MySQL + Redis

572 HTTP requests across 5 JVMs. Expected negative responses are included.

| # | Service | Operation | 200 | 4xx | 503 | Result |
|---|---|---|---:|---:|---:|---|
|1|identity|`POST /api/v1/auth/wx-login`|5|3|0|PASS|
|2|identity|`POST /api/v1/auth/refresh`|1|4|0|PASS|
|3|identity|`GET /api/v1/users/me`|7|1|0|PASS|
|4|identity|`POST /api/v1/referral/bind`|9|4|0|PASS|
|5|identity|`POST /api/v1/referral/poster`|2|4|0|PASS|
|6|geo|`GET /api/v1/geo/reverse`|1|1|0|PASS|
|7|geo|`GET /api/v1/warehouses/route`|3|4|0|PASS|
|8|geo|`GET /api/v1/warehouses/nearby`|1|1|0|PASS|
|9|geo|`GET /api/v1/fences`|1|2|0|PASS|
|10|geo|`POST /api/v1/fences`|5|7|0|PASS|
|11|geo|`PUT /api/v1/fences/{id}`|1|5|0|PASS|
|12|geo|`DELETE /api/v1/fences/{id}`|1|3|0|PASS|
|13|catalog|`GET /api/v1/banners`|2|0|0|PASS|
|14|catalog|`GET /api/v1/products`|15|0|0|PASS|
|15|catalog|`GET /api/v1/products/{id}`|3|0|0|PASS|
|16|catalog|`GET /api/v1/products/{id}/stock`|21|1|0|PASS|
|17|catalog|`POST /api/v1/cart/topup-suggest`|4|3|0|PASS|
|18|catalog|`POST /api/v1/greeting-cards`|3|6|0|PASS|
|19|trade, trade2|`POST /api/v1/orders/precheck`|7|7|0|PASS|
|20|trade, trade2|`POST /api/v1/orders`|52|25|1|PASS|
|21|trade|`GET /api/v1/orders`|1|1|0|PASS|
|22|trade, trade2|`GET /api/v1/orders/{orderNo}`|12|2|0|PASS|
|23|trade, trade2|`POST /api/v1/orders/{orderNo}/pay`|7|5|0|PASS|
|24|trade, trade2|`POST /api/v1/orders/{orderNo}/cancel`|15|5|0|PASS|
|25|trade|`POST /api/v1/orders/{orderNo}/refund`|4|4|0|PASS|
|26|trade, trade2|`POST /api/v1/orders/{orderNo}/confirm-receipt`|9|5|0|PASS|
|27|trade|`GET /api/v1/orders/{orderNo}/status-log`|1|2|0|PASS|
|28|trade, trade2|`POST /api/v1/callbacks/payment`|7|12|0|PASS|
|29|trade, trade2|`POST /api/v1/callbacks/refund`|10|11|0|PASS|
|30|trade, trade2|`POST /api/v1/deliveries`|4|7|0|PASS|
|31|trade, trade2|`GET /api/v1/deliveries/{deliveryNo}/track`|7|2|0|PASS|
|32|trade|`POST /api/v1/deliveries/{deliveryNo}/tip`|1|5|0|PASS|
|33|trade, trade2|`POST /api/v1/deliveries/{deliveryNo}/escalate`|16|7|0|PASS|
|34|trade, trade2|`POST /api/v1/callbacks/delivery`|26|9|0|PASS|
|35|trade|`GET /api/v1/settlements/ledger`|3|2|0|PASS|
|36|trade|`GET /api/v1/settlements/summary`|4|2|0|PASS|
|37|trade|`GET /api/v1/settlements/statements`|3|2|0|PASS|
|38|trade|`POST /api/v1/settlements/statements/export`|4|6|0|PASS|
|39|trade|`POST /api/v2/profit-share/execute`|4|6|0|PASS|
|40|trade|`POST /api/v2/profit-share/rollback`|2|7|0|PASS|
|41|trade|`POST /api/v2/callbacks/profit-share`|2|9|0|PASS|
|42|geo|`GET /api/v1/admin/warehouses`|1|2|0|PASS|
|43|geo|`POST /api/v1/admin/warehouses`|1|8|0|PASS|
|44|geo|`PUT /api/v1/admin/warehouses/{id}/audit`|1|3|0|PASS|
|45|geo|`PUT /api/v1/admin/warehouses/{id}/status`|5|4|0|PASS|
|46|catalog|`GET /api/v1/admin/products`|1|2|0|PASS|
|47|catalog|`POST /api/v1/admin/products`|1|9|0|PASS|
|48|catalog|`PUT /api/v1/admin/products/{id}`|8|6|0|PASS|
|49|trade|`GET /api/v1/admin/orders`|1|2|0|PASS|
|50|trade|`POST /api/v1/admin/orders/{orderNo}/intervene`|1|8|0|PASS|
|51|trade|`GET /api/v1/admin/dashboard/overview`|1|2|0|PASS|
|52|trade|`GET /api/v1/admin/reports/fulfillment`|1|2|0|PASS|
|53|trade|`GET /api/v1/admin/audit-logs`|3|2|0|PASS|
|54|trade|`POST /api/v1/voice-calls`|1|7|0|PASS|
|55|trade|`GET /api/v1/voice-calls/{id}`|1|2|0|PASS|
|56|trade|`POST /api/v1/notifications`|1|6|0|PASS|
