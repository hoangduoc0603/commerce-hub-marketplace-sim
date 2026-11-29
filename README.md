# marketplace-sim

Simulator của sàn cho commerce-hub (SRS chương 8). Giai đoạn 1 có phương ngữ Shopee: trang ủy quyền, đổi code lấy token,
refresh token xoay vòng, ký HMAC, `get_shop_info` (SIM-01..06). Đường dẫn, tham số, chữ ký và mã lỗi theo tài liệu Shopee
Open Platform v2, để adapter viết cho sim chạy được với Shopee thật chỉ bằng cách đổi base URL và khóa.
Nguồn và các điểm chưa xác minh: `docs/research/2026-11-shopee-auth.md` (repo `docs`).

## Cổng

| Cổng | Nội dung | Ra ngoài qua `edge` |
|---|---|---|
| 8080 | API Shopee `/api/v2/...`, trang ủy quyền `/auth` | Có (`shopee-sim.lab.internal`, ticket 15) |
| 8081 | Actuator: `/actuator/health`, `/actuator/prometheus` | Không |
| 8082 | Admin API `/admin/...` | Không: `kubectl port-forward` hoặc trong cụm |

## Chạy trên máy

```bash
./gradlew bootTestRun
```

PostgreSQL và PgBouncer của Testcontainers, DB mới mỗi lần chạy.

## Dựng kịch bản bằng admin API

```bash
# App (partner). Bỏ partnerId/partnerKey thì sim tự sinh; redirectDomain bỏ trống thì không kiểm domain của redirect_uri.
curl -s -XPOST localhost:8082/admin/apps -H 'Content-Type: application/json' \
  -d '{"name":"commerce-hub","redirectDomain":"seller.lab.internal"}'

# Một Shop, hoặc một lô (tối đa 10 000 mỗi lần).
curl -s -XPOST localhost:8082/admin/shops -H 'Content-Type: application/json' -d '{"name":"Shop A"}'
curl -s -XPOST localhost:8082/admin/shops/batch -H 'Content-Type: application/json' -d '{"count":5000}'

# "Hết hạn ngay": ACCESS_TOKEN, REFRESH_TOKEN hoặc AUTHORIZATION của một cặp App × Shop.
curl -s -XPOST localhost:8082/admin/apps/2100001/shops/100000001/expire -H 'Content-Type: application/json' \
  -d '{"target":"ACCESS_TOKEN"}'

# Giả định AS-xx (SIM-02): xem, ghi đè, xóa ghi đè.
curl -s localhost:8082/admin/settings
curl -s -XPUT localhost:8082/admin/settings/shopee.expire-in-format -H 'Content-Type: application/json' \
  -d '{"value":"UNIX_TIMESTAMP"}'
curl -s -XDELETE localhost:8082/admin/settings/shopee.expire-in-format
```

Ủy quyền: mở `http://localhost:8080/auth?partner_id=<id>&auth_type=seller&response_type=code&redirect_uri=<url>[&state=…]`,
nhập Shop ID, bấm "Confirm Authorization"; trình duyệt chuyển về `redirect_uri?code=…&shop_id=…&state=…`.

## Cấu trúc

- `core`: App, Shop, ủy quyền, code, token, cấu hình hai lớp. Không biết sàn nào.
- `dialect.shopee`: đường dẫn, chữ ký, mã lỗi, thời hạn của Shopee.
- Bộ test tuân thủ: test tên `SIM0x_…`, fixture chép nguyên văn tài liệu ở `ShopeeDocFixtures`.
