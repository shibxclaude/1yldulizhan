# Global Shop — 海外独立站

Java 25 · Spring Boot 4.2 · PostgreSQL 19 · Thymeleaf SSR（利于 SEO）· Stripe Checkout

一个可以直接部署的跨境独立站单体应用：前台商城（英文）+ 管理后台（中文）。

## 功能模块

| 模块 | 内容 |
|---|---|
| 商品展示 | 首页（推荐 / 新品 / 分类入口）、分类页、全站搜索、排序分页、商品详情（多图、多 SKU、划线价、库存提示）、SEO 标题和描述 |
| 购物车 | Session 购物车，游客可用；价格和库存每次都从数据库实时读取，不会出现旧价格 |
| 下单 | 游客或登录下单，全球国家/地区地址表单，运费（固定运费 + 满额包邮），**下单即原子扣库存**，超卖不可能发生 |
| 支付 | `PaymentGateway` 抽象；Stripe Checkout（银行卡 / Apple Pay / Google Pay 等，由 Stripe 后台开关），webhook 签名校验 + 事件幂等；本地开发用 mock 支付页 |
| 订单生命周期 | 待支付 → 已支付 → 已发货 → 已完成；超时未付自动取消并返还库存；顾客可自助取消；后台全额退款（未发货自动返还库存）；Stripe 后台手动退款也会同步 |
| 商品管理 | 商品 CRUD、草稿/上架/下架、多 SKU（价格、划线价、库存、重量、排序、启停）、图片上传/外链/设封面、分类管理 |
| 后台管理 | 概览（待发货、待支付、今日订单、30 天成交额、库存预警）、订单筛选与详情、发货填物流单号、取消、退款、内部备注、用户管理（启用/禁用、角色） |
| 账号 | 注册登录（BCrypt），“我的订单”，管理员账号首次启动自动创建 |

## 用 Claude Code 开发

工程自带 `CLAUDE.md`（项目现状、命令、不能破坏的约束）和两个命令：

- `/bringup`：首次上手，检查环境、修编译问题、启动并冒烟测试
- `/smoke`：用 curl 走一遍浏览 → 下单 → mock 支付 → 后台页面

## 快速开始

```bash
# 1. 启动 PostgreSQL 19
docker compose up -d db

# 2. 运行应用（mock 支付；PAYMENT_PROVIDER 没有默认值，必须显式设置）
export PAYMENT_PROVIDER=mock
export ADMIN_PASSWORD='change-me-please'   # 至少 10 位
mvn spring-boot:run
```

- 前台：http://localhost:8080 （V2 迁移自带 4 个示例商品，不需要可在首次启动前删除 `V2__demo_data.sql`）
- 后台：http://localhost:8080/admin ，用 `admin@example.com` / `ADMIN_PASSWORD` 登录

整套容器化：`ADMIN_PASSWORD=... PAYMENT_PROVIDER=mock docker compose up -d --build`（或写进 `.env`）

## 接入 Stripe

1. 在 Stripe Dashboard 拿到 Secret key（`sk_live_...` / 测试用 `sk_test_...`）。
2. 新建 webhook 端点 `https://你的域名/payment/webhook/stripe`，订阅事件：
   `checkout.session.completed`、`checkout.session.async_payment_succeeded`、
   `checkout.session.async_payment_failed`、`checkout.session.expired`、`charge.refunded`，
   复制 Signing secret（`whsec_...`）。
3. 设置环境变量并重启：

```bash
PAYMENT_PROVIDER=stripe
STRIPE_SECRET_KEY=sk_test_...
STRIPE_WEBHOOK_SECRET=whsec_...
SHOP_BASE_URL=https://shop.example.com
```

本地联调：`stripe listen --forward-to localhost:8080/payment/webhook/stripe`，把它打印的 `whsec_...` 设为 `STRIPE_WEBHOOK_SECRET`。

支付流程：下单 → 扣库存 → 创建 Checkout Session → 跳转 Stripe → webhook 确认收款 → 订单变为“已支付”。
订单状态**只认 webhook**，success 跳转页只是展示，所以伪造回跳 URL 没有用。

## 配置项（环境变量）

| 变量 | 默认值 | 说明 |
|---|---|---|
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | `jdbc:postgresql://localhost:5432/shop` / `shop` / `shop` | 数据库 |
| `SHOP_NAME` | Global Shop | 店名 |
| `SHOP_BASE_URL` | http://localhost:8080 | 对外地址，用于支付回跳和图片绝对路径 |
| `SHOP_CURRENCY` | USD | 结算币种（ISO 4217） |
| `SHOP_TIMEZONE` | Asia/Shanghai | 店铺营业时区（IANA 名称）：后台显示的时间和概览里的“今日”按它算；前台给顾客看的时间仍是 UTC |
| `SHIPPING_FLAT_RATE` / `SHIPPING_FREE_THRESHOLD` | 8.00 / 99.00 | 运费 / 包邮门槛（0 = 不包邮） |
| `ORDER_PAYMENT_TIMEOUT` | 35m | 未支付订单保留时长 |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | admin@example.com / 空 | 没有管理员时自动创建 |
| `MAIL_HOST` / `MAIL_PORT` | 无 / 587 | 发顾客邮件的 SMTP 服务器；不设置时邮件只写进日志，后台显示“未发送”。本地开发用 `docker compose up -d mailpit`，`MAIL_HOST=localhost MAIL_PORT=1025`，收件箱在 http://localhost:8025 |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | 无 | SMTP 账号；`MAIL_SMTP_AUTH`、`MAIL_STARTTLS` 默认 true，Mailpit 要设为 false |
| `MAIL_FROM` / `MAIL_REPLY_TO` | no-reply@localhost / 无 | 发件地址（要用邮件服务商验证过的域名）和顾客回复时的地址 |
| `SHOP_SUPPORT_EMAIL` | 无（退回到 `MAIL_REPLY_TO`） | 退换货、取消订单、隐私请求的联系邮箱，显示在 `/returns`、`/privacy` 和页脚；都没设时页面改为“回复订单邮件” |
| `RETURN_WINDOW_DAYS` | 30 | 收货后可退货的天数（14–365，欧盟法定无理由撤回期是 14 天），显示在退换货政策、商品页和结账页 |
| `STORAGE_TYPE` | local | 商品图片存放位置：`local`（`STORAGE_DIR` 目录，只适合单机）或 `s3`（S3 / R2 / 其他 S3 兼容存储） |
| `S3_BUCKET` / `S3_REGION` | 无 / us-east-1 | 存储桶和区域；Cloudflare R2 的区域填 `auto` |
| `S3_ENDPOINT` | 无 | AWS 留空；R2 填 `https://<账号ID>.r2.cloudflarestorage.com`；本地 RustFS 填 `http://localhost:9000` 并设 `S3_PATH_STYLE=true` |
| `S3_ACCESS_KEY` / `S3_SECRET_KEY` | 无 | 留空则用 AWS 默认凭证链（IAM 角色、`AWS_ACCESS_KEY_ID` 等）。只需要这个桶的读写删权限 |
| `S3_PUBLIC_URL` | 无（s3 时必填） | 浏览器加载图片的地址：CDN 域名或公开桶地址，不带结尾斜杠；店铺是 https 时它也必须是 https |
| `STORAGE_MIGRATE_LOCAL_UPLOADS` | false | 从本地切到 S3 时设为 true 启动一次：把 `/uploads/` 图片传到桶里并改写数据库地址，完成后删掉这个变量 |
| `PAYMENT_PROVIDER` | 无（必填） | `mock` 或 `stripe`；不设置则拒绝启动；`SHOP_BASE_URL` 是 https 时不允许 mock |
| `STORAGE_DIR` | ./data/uploads | 商品图片目录 |

## 代码结构

```
com.globalshop
├── config      Security、静态资源、配置属性、管理员初始化
├── common      BaseEntity、金额换算、slug、格式化、国家列表、异常
├── user        用户、登录、注册
├── catalog     分类、商品、SKU、图片、前台查询与后台维护、文件存储
├── cart        Session 购物车、计价、运费
├── order       订单、下单扣库存、状态流转、超时取消任务
├── payment     支付抽象、Stripe、Mock、webhook 签名校验与处理
└── web
    ├── store   前台控制器
    ├── admin   后台控制器
    └── payment Stripe webhook、Mock 支付页
```

## 关键设计

- **防超卖**：`UPDATE ... SET stock = stock - ? WHERE id = ? AND stock >= ?`，返回 0 即整单回滚。
- **并发安全**：支付回调、取消、发货、退款都会先 `SELECT ... FOR UPDATE` 锁住订单行，多实例部署也安全。
- **Webhook 幂等**：`payment_events(provider, event_id)` 唯一约束，事件登记和业务变更在同一个事务里。
- **金额校验**：webhook 的实付金额和币种要和下单时一致，否则不标记已支付，只写后台备注提醒人工处理。
- **超时与晚到付款**：结账会话打开期间订单不会过期；如果订单被取消后才收到付款，会尝试重新锁库存，并在后台备注里提醒。
- **游客访问订单**：订单链接带 24 字节随机 token，做常量时间比较。
- **价格快照**：订单明细复制商品名、SKU、单价，之后改商品不影响历史订单。

## 上线前建议

- 图片换成 S3 / R2 / OSS + CDN（替换 `StorageService`）
- 加订单邮件通知（下单、发货），可以用 spring-boot-starter-mail 或 SES / Postmark
- 需要代收税费时开启 Stripe Tax，在 `StripePaymentGateway` 里加 `automatic_tax[enabled]=true`
- 多币种：目前全站一个结算币种；如需多币种，按地区切换 `currency` 并维护价格表
- 放在 HTTPS 反向代理后面（已开启 `forward-headers-strategy`），会话 cookie 设为 `secure`
- 完善隐私政策、退换货政策页面和 Cookie 提示（GDPR）
