# Global Shop — 海外独立站

跨境 B2C 独立站单体应用：前台商城（英文，面向海外顾客）+ 管理后台（中文，`/admin`）。
Java 25 · Spring Boot 4.2 · PostgreSQL 19 · Spring Data JPA (Hibernate) · Flyway · Thymeleaf SSR · Spring Security · Stripe Checkout

## 当前状态

2026-12-09 已在 JDK 25.0.5 + Maven 3.9.12 + Spring Boot 4.2.0 下编译、启动并跑通（Java 代码未改动）：

- `mvn -B -q compile` 通过，`mvn -B test` 全部用例通过（2026-12-10 为 68 个，含集成测试）
- `docker compose up -d db` + `mvn spring-boot:run` 启动正常，Flyway 迁移和 `ddl-auto: validate` 通过
- 冒烟流程走通：浏览 → 加购 → 结账（含校验错误）→ mock 支付 → 后台发货 → 顾客订单页显示物流
- `docker compose up -d --build` 整套容器化也跑通：镜像构建成功，app 以非 root 用户 `shop` 运行，下单、mock 支付、后台发货、图片上传到 `/data/uploads` 卷都正常

已知提示：Flyway 启动时警告 PostgreSQL 19 比它验证过的最新版本（18）新，目前能用，Flyway 有新版本时升级。

还没验证过：`PAYMENT_PROVIDER=stripe` 真实走一遍 Stripe Checkout 和 webhook。

## 环境与命令

需要 JDK 25（推荐 SDKMAN：`sdk install java 25-tem`）、Maven 3.9+、Docker（跑 PG 19）。

```bash
cp .env.example .env              # 填 ADMIN_PASSWORD（≥10 位，不加引号）；`SHOP_DEMO_DATA=true` 给新库放示例商品；应用启动时自动读取 ./.env
docker compose up -d db           # PostgreSQL 19：只监听本机 127.0.0.1:5432，库/用户/密码默认都是 shop，生产用 DB_PASSWORD 换掉（compose 文件要求 ADMIN_PASSWORD，没有 .env 时先 export）
mvn spring-boot:run               # http://localhost:8080 ，后台 /admin
mvn -B -q compile                 # 只编译
mvn -B test                       # 单元测试 + Testcontainers 集成测试（继承 `PostgresIntegrationTest`，共用一个 postgres:19 容器；没有 Docker 时自动跳过）
                                  # 每个集成测试类只改自己的 SKU（类注释里写明），并发测试用 `Concurrently.run`
                                  # `StripeWebhookFlowTest` 以 stripe 模式启动，真实网关连本地假 Stripe API，webhook 用真签名
docker compose up -d --build      # 整套容器化（app + db）；构建上下文只含 pom.xml 和 src/（见 .dockerignore）
docker compose exec db psql -U shop -d shop
```

改页面时不用重启：模板和静态文件直接从源码目录读取、关缓存。

```bash
THYMELEAF_CACHE=false mvn spring-boot:run -Dspring-boot.run.arguments="--spring.thymeleaf.prefix=file:src/main/resources/templates/ --spring.web.resources.static-locations=file:src/main/resources/static/ --spring.web.resources.cache.period=0"
```

`PAYMENT_PROVIDER` 没有默认值，不设置就拒绝启动；`.env.example` 里是 `mock`。mock 模式下单后跳到 `/payment/mock/{sessionId}`，点按钮就模拟支付成功。`SHOP_BASE_URL` 是 https 时不允许用 mock（`ShopProperties` 构造时校验）。
开发机的 `.env` 只放测试密钥（`sk_test_...`），不要放生产密钥。

## 代码结构

`com.globalshop`：

- `config`：Security、`/uploads` 静态资源、`ShopProperties`（`shop.*` 配置及启动校验）、管理员初始化；`AccountRevalidationFilter` 每个请求核对账号，被禁用、删除或改了角色的会话立即登出；`LoginThrottleFilter` + `user/LoginAttempts` 限制登录试密码：同一邮箱 15 分钟内输错 10 次、同一 IP 输错 20 次后暂时拒绝登录（内存计数，单节点有效；IP 取自 X-Forwarded-For，反向代理必须覆盖这个头）
- `common`：`BaseEntity`、`Money`（金额 ↔ 最小货币单位）、`Slugs`、`Formats`（模板里的 `@fmt`：前台 `dt` 用 UTC，后台 `adminDt` 用 `SHOP_TIMEZONE`，后台表头用 `${shopZone}` 标出时区）、`Countries`、异常
- `user`：用户、登录（`ShopUserPrincipal`）、注册（邮箱已存在时和新注册返回完全相同的页面，防止探测哪些邮箱有账号）
- `catalog`：分类、商品、SKU（`ProductVariant`）、图片；`CatalogService` 是前台只读查询，`ProductAdminService` 是后台写操作
- 商品图片存储：`StorageService` 负责校验和事务同步（提交后才删文件、回滚时删掉刚传的），文件放在 `ImageStore`：`STORAGE_TYPE=local`（默认，`LocalImageStore`，`/uploads/...`，只适合单机）或 `s3`（`S3ImageStore`，AWS S3 / Cloudflare R2 / 任何 S3 兼容服务，配置在 `S3Settings`）。数据库里存的就是页面用的 URL（S3 是 `S3_PUBLIC_URL/uploads/...` 的完整地址），对象带一年的 immutable 缓存头。从本地切到 S3：带 `STORAGE_MIGRATE_LOCAL_UPLOADS=true` 启动一次（`LocalUploadsMigration`，可重复执行，本地文件保留作备份）。本地开发用 `docker compose up -d rustfs rustfs-init`（RustFS，S3 兼容；MinIO 已不再发布社区镜像）
- `cart`：Session 购物车（只存 variantId → 数量），`CartService` 每次按数据库实时计价
- Session 用 Spring Session JDBC 存在 PostgreSQL（`spring_session` 表，cookie 名 `SESSION`）：重启不丢、可多节点。有效期看 `spring.session.timeout`（不是 `server.servlet.session.timeout`）：新 session 2 小时，加购或登录后由 `config/SessionLifetime` 延到 7 天。带 POST 表单的页面（CSRF token）会给匿名访客建 session，所以 Thymeleaf 关了边渲染边输出（`produce-partial-output-while-processing: false`），否则渲染到一半才建 session 时响应已提交、cookie 写不出去。放进 session 的对象必须 `Serializable`。每个请求拿到的是自己反序列化的副本，同一浏览器的并发请求最后写入者胜出，不要在 session 对象上用锁做并发控制（要防重就靠数据库约束）。前台页头的购物车数量不会主动创建 session（`StoreModelAdvice.cartCount`）
- `order`：订单、下单、状态流转、`OrderExpiryJob`（每分钟取消超时未付订单）
- `notify`：顾客邮件（付款后订单确认、首次发货通知）。状态变化时 `OrderEmails.enqueue` 在同一事务里写 `order_emails` 发件箱（每单每种只有一条），`OrderEmailJob` 每 15 秒用 `for update skip locked` 逐封认领、发送、记结果，失败按 1m/5m/30m/2h/6h 重试后标为失败（概览会提示，订单详情可重新发送）。正文 `templates/mail/order.html`（英文、内联样式），纯文本版在 `OrderEmailComposer`。没设 `MAIL_HOST` 时只写日志、标为“未发送”。邮件健康检查关掉了（`management.health.mail.enabled: false`）：`/actuator/health` 只反映应用能否服务，发信问题看后台概览，`HealthEndpointTest` 守着。本地 `docker compose up -d mailpit`，收件箱 http://localhost:8025
- 政策页（`web/store/PolicyController`）：`/returns` 退换货（期限 `RETURN_WINDOW_DAYS`，默认 30 天；无理由退货运费顾客付，质量问题/发错货店铺付）、`/privacy` 隐私政策（含 `#cookies` Cookie 清单）。联系邮箱 `SHOP_SUPPORT_EMAIL`，没设时用 `MAIL_REPLY_TO`。配置在 `config/PolicySettings`。政策文字是承诺，改业务规则（新增 cookie、加营销邮件、改退款方式）时要同步改页面和“Last updated”日期；上线前请法务过一遍
- Cookie 提示：只用必要 cookie，所以是告知型（没有同意/拒绝）。没有 `cookie_notice` cookie 时页脚片段渲染底部提示条；“Dismiss” 是 GET 表单（`/cookie-notice?next=`，不建 session、只接受本站路径），`app.js` 有 JS 时直接写 cookie 不刷新。以后加统计/广告 cookie 必须先改成征求同意，并更新隐私政策的 Cookie 一节
- 备份：compose 的 `backup` 服务（`backup/Dockerfile`、`backup.sh`、`restore.sh`，镜像基于 postgres:19，版本跟数据库一致）每天 `pg_dump` 到 `BACKUP_DIR`，可选复制到异地桶、请求监控地址；用法见 README“备份与恢复”。升级 PostgreSQL 大版本时两处镜像一起改
- `payment`：`PaymentGateway` 抽象，Stripe / Mock 两个实现，webhook 签名校验与处理
- `web/store` 前台控制器，`web/admin` 后台控制器，`web/payment` webhook 和 mock 支付页

模板：`templates/store`（英文）、`templates/admin`（中文）、`templates/payment`。样式：`static/css/store.css`、`static/css/admin.css`。
脚本：`static/js/app.js`（前后台共用的渐进增强：图库、数量加减、防重复提交、`data-confirm`、`select[data-autosubmit]`、未保存提醒）；页面不开 JS 也必须能用。
CSP（`SecurityConfig.contentSecurityPolicy`）只允许本站脚本和样式：模板里不能写 `<script>` 内联代码、`onclick`/`onchange` 等内联事件、`style="..."` 属性，行为放进 `app.js`、样式放进 CSS。图片允许任意 https 来源（`S3_PUBLIC_URL` 是 http 时自动加上它的源，用于本地 RustFS）；表单提交只允许本站和 `checkout.stripe.com`。字体自托管在 `static/fonts/`（Archivo、Courier Prime）。
数据库迁移：`db/migration/V1__init.sql`（建表）、`db/demo/V2__demo_data.sql`（示例商品，只在 `SHOP_DEMO_DATA=true` 时加载，见 `config/DemoDataFlyway`；生产库从 V1 直接到 V3，没有 V2；这个文件内容不能改，否则旧开发库校验失败）、`V3__order_stock_reserved.sql`（订单是否占着库存）、`V4__spring_session.sql`（session 表）、`V5__order_checkout_token.sql`（结账防重）、`V6__payment_refunded_amount.sql`（累计退款金额）、`V7__order_emails.sql`（邮件发件箱）。

## 前端设计

- 设计规范在 `DESIGN.md`（精简版，完整版在 `.impeccable/design-full.md`），产品定位在 `PRODUCT.md`，前后台各自的设计方向在 `.impeccable/surfaces/`。改界面前先读这些。
- 前台“标本档案馆”：冷灰绿卡纸底、深色钢板页头/页脚、靛蓝 `#2a3a9e` 是唯一的操作色；价格、编号、SKU 等数据用 Courier Prime，其余用 Archivo。后台克制的中文操作界面，用系统中文字体，不用前台的胶带、印章等装饰。
- 颜色、字号、圆角、间距都用 CSS 里的变量（`--color-*`、`--text-*` / `--fs-*`、`--radius-*`、`--space-*`），新值要先加进 `DESIGN.md` 再用。
- 改完页面在 390 / 768 / 1440 三个宽度看一遍，后台再看 1024。
- 项目装了 Impeccable 设计检测 hook（`.impeccable/config.json`），编辑模板/CSS 后会自动提示问题；`config.local.json` 是个人配置，不提交。

## 订单与支付流程

状态：`PENDING_PAYMENT → PAID → SHIPPED → COMPLETED`；`PENDING_PAYMENT → CANCELLED`（超时 / 顾客 / 后台）；`PAID/PAYMENT_REVIEW/SHIPPED/COMPLETED → REFUNDED`。

`PAYMENT_REVIEW`（待核对款项）：钱已到账但订单不能自动往下走，等管理员“确认收款”（→ `PAID`）或退款。三种情况会进入：实付金额/币种和支付记录不一致；顾客或后台取消后又收到付款；超时取消后收到付款但库存已不够。只有“超时取消后付款且库存还在”才直接恢复为 `PAID`。过期任务只处理 `PENDING_PAYMENT`，不会动 `PAYMENT_REVIEW`。

`orders.stock_reserved`：订单当前是否占着仓库里的库存。下单置 true；发货、取消、退款返还库存后置 false。返还库存只看这个标志，不要再按状态推断。

1. `OrderService.placeOrder` 按购物车实时价格建单，逐个 `decreaseStock` 原子扣库存，任何一个失败整单回滚。
2. `PaymentService.startCheckout` 创建支付会话（还没过期的会话会复用），并把订单过期时间延到会话过期之后。
3. 只有 webhook（mock 模式下是 mock 支付页）调用 `handlePaymentSucceeded` 才会把订单标为已支付；success 回跳页只做展示。
4. 取消订单会发布 `OrderCancelledEvent`，事务提交后关闭还开着的支付会话。

## 不能破坏的约束

- 扣库存只能用 `ProductVariantRepository.decreaseStock`（带 `stock >= qty` 条件的 update），不要读出来改了再写回。
- 后台改库存按差量：SKU 表单带 `originalStock`（打开表单时的库存），保存时用 `adjustStock` 加上 `stock - originalStock`，不会覆盖表单打开期间卖掉的库存。
- 改订单状态前必须先用 `findForUpdateById` / `findForUpdateByOrderNo` 锁住订单行。
- 支付结果只认 webhook / 网关回调。webhook 先 `registerEvent` 做幂等，并且和业务变更在同一个事务里。
- 处理支付回调时先锁订单行，再从数据库重新读 `Payment`（`PaymentService.fresh`）。open-in-view 下同一请求里先读过的实体是旧的，锁之前读到的状态不能用来判断是否已处理。
- 结账表单带一次性 `checkoutToken`（`CheckoutTokens` 记录本 session 发过哪些），下单时存进 `orders.checkout_token`（唯一索引）。`placeOrder` 先插订单行再扣库存，重复提交在唯一索引上失败、不碰库存，然后跳到第一单的支付页。
- 回调的金额和币种必须与 `Payment` 记录一致，才能置为已支付。
- `payments.refunded_amount` 是累计退款额。Stripe 后台的部分退款（`charge.refunded` 且 `refunded=false`）只记金额、写内部备注，不改订单状态；全额退款才转 `REFUNDED`。
- 删除图片文件用 `StorageService.deleteAfterCommit`（事务提交后才删）；上传的文件在事务回滚时自动删掉。外部图片地址只接受 https。
- 给顾客发邮件只能走 `OrderEmails.enqueue`（和订单变更同一事务），不要在业务代码里直接调 `JavaMailSender`：事务回滚会发出不该发的邮件，发信失败也会拖垮订单操作。
- 订单明细是快照（名称、SKU、单价），不要改成关联商品的实时数据。
- 游客订单链接靠 `accessToken`，比较时用 `OrderService.tokenMatches`（常量时间）。
- 金额一律用 `BigDecimal`，库里是 `numeric(12,2)`；传给支付通道时用 `Money.toMinorUnits`。
- `MockPaymentGateway` 只用于开发；生产必须 `PAYMENT_PROVIDER=stripe`。

## 编码约定

- 新增环境变量（`application.yml` 里的 `${X:默认值}`）要同时加到 `docker-compose.yml` 的 app 服务，默认值写成一样的（`${X:-默认值}`，不能留空：空串会盖掉 yml 默认值），并补到 README 和 `.env.example`。`ComposeEnvironmentTest` 会检查漏传和默认值不一致
- 数据库变更只能新增 Flyway 迁移 `V{n}__描述.sql`，不要改已经执行过的迁移。`ddl-auto=validate`，改实体就要配迁移。
- 构造器注入，不用 Lombok。
- 给用户看的业务错误抛 `BusinessException`（消息会直接显示），找不到资源抛 `NotFoundException`。前台文案用英文，后台用中文。
- Thymeleaf：循环里引用片段要写成 `<th:block th:each="..."><a th:replace="..."></a></th:block>`。不要把 `th:each` 和 `th:replace` 放在同一个元素上，`th:replace` 优先级更高，循环会失效。
- Thymeleaf 不允许在 `th:attr` 等属性里直接调 bean（`${@fmt...}`），会报 "Instantiation of new objects and access to static classes or parameters is forbidden"；先在外层用 `th:with` 算好再引用。
- POST 表单都走 Spring Security 的 CSRF（带 `th:action` 的表单 Thymeleaf 会自动加 `_csrf`），只有 `/payment/webhook/**` 豁免。
- 改完代码至少跑 `mvn -B -q compile` 和 `mvn -B test`；动了页面或下单/支付流程，再跑 `/smoke`。

## 待办（按优先级）

1. 用 Stripe 测试密钥验证真实支付流程（Checkout + webhook，见“当前状态”）
2. Stripe Tax、多币种、优惠码（`orders.discount` 字段已预留）
