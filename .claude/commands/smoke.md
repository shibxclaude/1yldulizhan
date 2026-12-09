---
description: 冒烟测试：启动应用，用 curl 走一遍浏览、下单、mock 支付和后台页面
---

前提：数据库已启动（`docker compose up -d db`），`PAYMENT_PROVIDER=mock`。

1. 如果 8080 端口上没有应用在跑，就在后台启动 `PAYMENT_PROVIDER=mock mvn -B -q spring-boot:run`，日志写到 `/tmp/shop.log`，等 `/actuator/health` 返回 UP（最多 90 秒）。
2. 用 curl 加 cookie jar 逐步检查，每一步打印状态码。哪一步失败，就贴出 `/tmp/shop.log` 里相关的报错：
   - `GET /`、`/products`、`/c/apparel`、`/p/organic-cotton-tee` 都是 200
   - 从商品页解析 `_csrf` 和第一个 `variantId`，`POST /cart/add` 应 302 到 `/cart`；`GET /cart` 页面里有商品名
   - `GET /checkout` 解析 `_csrf`，`POST /checkout`（email、fullName、line1、city、postalCode、country=US）应 302 到 `/payment/mock/...`
   - 打开 mock 支付页，`POST .../pay` 应 302 到 `/orders/{orderNo}?token=...`，该页面显示 Paid
   - 未登录 `GET /admin` 应 302 到 `/login`
   - 换一个新的 cookie jar，用 `.env` 里的管理员账号登录（`POST /login`，字段 username / password / `_csrf`），然后 `/admin`、`/admin/orders`、刚才那个订单的详情页（从订单列表解析 id）、`/admin/products`、`/admin/products/new`、`/admin/products/1`、`/admin/categories`、`/admin/users` 都是 200，页面里没有 Whitelabel 错误或模板异常
3. 用 psql 确认刚才买的 SKU 库存减少了对应数量。
4. 用表格汇报每一步的结果。如果应用是你启动的，测试完把它停掉。
