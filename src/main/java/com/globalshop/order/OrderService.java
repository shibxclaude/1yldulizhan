package com.globalshop.order;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.globalshop.cart.Cart;
import com.globalshop.cart.CartLine;
import com.globalshop.cart.CartService;
import com.globalshop.cart.CartView;
import com.globalshop.catalog.ProductVariantRepository;
import com.globalshop.common.BusinessException;
import com.globalshop.common.Countries;
import com.globalshop.common.NotFoundException;
import com.globalshop.config.ShopProperties;
import com.globalshop.notify.OrderEmailKind;
import com.globalshop.notify.OrderEmails;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final DateTimeFormatter NO_FORMAT = DateTimeFormatter.ofPattern("yyMMddHHmmss").withZone(ZoneOffset.UTC);
    private static final SecureRandom RANDOM = new SecureRandom();
    /** cancelReason written by the expiry job; a payment arriving after it is assumed still wanted. */
    static final String TIMEOUT_REASON = "Payment timeout";
    private static final EnumSet<OrderStatus> REVENUE_STATUSES =
            EnumSet.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.COMPLETED);

    private final OrderRepository orders;
    private final ProductVariantRepository variants;
    private final CartService cartService;
    private final ApplicationEventPublisher events;
    private final Duration paymentTimeout;
    private final ZoneId zone;
    private final OrderEmails emails;

    public OrderService(OrderRepository orders, ProductVariantRepository variants, CartService cartService,
                        ApplicationEventPublisher events, ShopProperties props, OrderEmails emails) {
        this.orders = orders;
        this.variants = variants;
        this.cartService = cartService;
        this.events = events;
        this.paymentTimeout = props.order().paymentTimeout();
        this.zone = props.zone();
        this.emails = emails;
    }

    // ===================== customer side =====================

    /** Creates an order from the cart and reserves stock atomically. The whole thing rolls back on any shortage. */
    @Transactional
    public ShopOrder placeOrder(Cart cart, CheckoutForm form, Long userId) {
        CartView view = cartService.view(cart);
        if (view.isEmpty()) {
            throw new BusinessException("Your cart is empty.");
        }
        if (!view.warnings().isEmpty()) {
            throw new BusinessException(String.join(" ", view.warnings()));
        }
        if (!Countries.isValid(form.getCountry())) {
            throw new BusinessException("Please select a valid country.");
        }

        ShopOrder order = new ShopOrder();
        Instant now = Instant.now();
        order.setOrderNo(unusedOrderNo(now));
        order.setAccessToken(newToken());
        order.setUserId(userId);
        order.setEmail(form.getEmail().trim().toLowerCase(Locale.ROOT));
        order.setCurrency(view.currency());
        order.setShippingAddress(new ShippingAddress(
                form.getFullName().trim(), trimToNull(form.getPhone()), form.getLine1().trim(), trimToNull(form.getLine2()),
                form.getCity().trim(), trimToNull(form.getState()), form.getPostalCode().trim(), form.getCountry()));
        order.setCustomerNote(trimToNull(form.getNote()));
        order.setExpiresAt(now.plus(paymentTimeout));
        order.setStockReserved(true);
        order.setCheckoutToken(StringUtils.hasText(form.getCheckoutToken()) ? form.getCheckoutToken() : null);

        for (CartLine line : view.lines()) {
            order.addItem(new OrderItem(line.productId(), line.variantId(), line.sku(), line.productName(),
                    line.variantTitle(), line.imageUrl(), line.unitPrice(), line.quantity()));
        }
        order.setSubtotal(view.subtotal());
        order.setShippingFee(view.shipping());
        order.setDiscount(BigDecimal.ZERO.setScale(2));
        order.setTotal(view.total());
        // Insert first: a duplicate submit of the same checkout page waits on the unique checkout_token index
        // here and then fails with DataIntegrityViolationException, before it touches any stock.
        ShopOrder saved = orders.saveAndFlush(order);
        for (CartLine line : view.lines()) {
            if (variants.decreaseStock(line.variantId(), line.quantity()) == 0) {
                throw new BusinessException("Sorry, \"" + line.displayName() + "\" just sold out or has less stock than requested.");
            }
        }
        log.info("Order {} placed: {} {} ({} items)", saved.getOrderNo(), saved.getTotal(), saved.getCurrency(), saved.getItemCount());
        return saved;
    }

    /** The order placed by a given checkout page, if any. */
    @Transactional(readOnly = true)
    public Optional<ShopOrder> findByCheckoutToken(String checkoutToken) {
        return StringUtils.hasText(checkoutToken) ? orders.findByCheckoutToken(checkoutToken) : Optional.empty();
    }

    @Transactional(readOnly = true)
    public ShopOrder findForCustomer(String orderNo, String token) {
        ShopOrder o = orders.findByOrderNo(orderNo).orElseThrow(() -> new NotFoundException("Order not found"));
        if (!tokenMatches(o, token)) {
            throw new NotFoundException("Order not found");
        }
        return o;
    }

    @Transactional(readOnly = true)
    public ShopOrder findForUser(String orderNo, Long userId) {
        ShopOrder o = orders.findByOrderNo(orderNo).orElseThrow(() -> new NotFoundException("Order not found"));
        if (userId == null || !userId.equals(o.getUserId())) {
            throw new NotFoundException("Order not found");
        }
        return o;
    }

    @Transactional(readOnly = true)
    public Page<ShopOrder> ordersOfUser(Long userId, int page) {
        return orders.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(Math.max(page, 0), 20));
    }

    @Transactional
    public void cancelByCustomer(String orderNo, String token) {
        ShopOrder o = orders.findForUpdateByOrderNo(orderNo).orElseThrow(() -> new NotFoundException("Order not found"));
        if (!tokenMatches(o, token)) {
            throw new NotFoundException("Order not found");
        }
        cancel(o, "Cancelled by customer");
    }

    public static boolean tokenMatches(ShopOrder o, String token) {
        return token != null && MessageDigest.isEqual(
                o.getAccessToken().getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8));
    }

    // ===================== lifecycle =====================

    /** Cancels an unpaid order and releases its stock. Caller must hold the row lock. */
    void cancel(ShopOrder o, String reason) {
        if (o.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("Only unpaid orders can be cancelled.");
        }
        releaseStock(o);
        o.setStatus(OrderStatus.CANCELLED);
        o.setCancelledAt(Instant.now());
        o.setCancelReason(reason);
        events.publishEvent(new OrderCancelledEvent(o.getId()));
        log.info("Order {} cancelled: {}", o.getOrderNo(), reason);
    }

    @Transactional
    public void cancelIfExpired(Long orderId) {
        orders.findForUpdateById(orderId).ifPresent(o -> {
            if (o.getStatus() == OrderStatus.PENDING_PAYMENT && o.getExpiresAt().isBefore(Instant.now())) {
                cancel(o, TIMEOUT_REASON);
            }
        });
    }

    @Transactional(readOnly = true)
    public List<Long> expiredOrderIds(int limit) {
        return orders.findExpiredIds(OrderStatus.PENDING_PAYMENT, Instant.now(), PageRequest.of(0, limit));
    }

    /**
     * Called by PaymentService (inside its transaction, with the order row locked) once money matching the
     * order total has been captured.
     */
    public void onPaymentSucceeded(ShopOrder o, String paymentRef) {
        switch (o.getStatus()) {
            case PENDING_PAYMENT -> {
                o.setStatus(OrderStatus.PAID);
                o.setPaidAt(Instant.now());
                emails.enqueue(o, OrderEmailKind.ORDER_CONFIRMED);
                log.info("Order {} paid ({})", o.getOrderNo(), paymentRef);
            }
            case CANCELLED -> {
                boolean timedOut = TIMEOUT_REASON.equals(o.getCancelReason());
                String why = timedOut ? "订单超时取消后收到付款 " + paymentRef
                        : "订单已取消（" + o.getCancelReason() + "）后收到付款 " + paymentRef;
                boolean reserved = reopenCancelled(o);
                if (timedOut && reserved) {
                    // The shopper just paid late: nothing to decide, carry on as a normal paid order.
                    o.setStatus(OrderStatus.PAID);
                    o.appendAdminNote("[系统] " + why + "，已重新锁定库存。");
                    emails.enqueue(o, OrderEmailKind.ORDER_CONFIRMED);
                } else {
                    // Either the shopper (or an admin) had cancelled on purpose, or the goods are gone.
                    holdForReview(o, why + (reserved ? "，库存已重新锁定" : "，但库存不足")
                            + "。请联系顾客后确认收款（转为待发货）或退款。");
                }
                log.warn("Order {} paid after cancellation; status now {}, stock re-reserved={}",
                        o.getOrderNo(), o.getStatus(), reserved);
            }
            default -> {
                o.appendAdminNote("[系统] 检测到重复付款 " + paymentRef + "，请核实并退款。");
                log.warn("Duplicate payment {} for order {} in status {}", paymentRef, o.getOrderNo(), o.getStatus());
            }
        }
    }

    /**
     * Called by PaymentService (row locked) when money was captured but the amount or currency differs from
     * the payment record. The order must not ship, and must not be auto-cancelled either: the money is real.
     */
    public void onPaymentMismatch(ShopOrder o, String detail) {
        switch (o.getStatus()) {
            case PENDING_PAYMENT -> holdForReview(o, "支付金额不一致：" + detail + "。核对无误可确认收款，否则请退款。");
            case CANCELLED -> {
                boolean reserved = reopenCancelled(o);
                holdForReview(o, "订单取消后收到金额不一致的付款：" + detail
                        + (reserved ? "，库存已重新锁定" : "，库存不足") + "。请核对后确认收款或退款。");
            }
            default -> o.appendAdminNote("[系统] 收到金额不一致的额外付款：" + detail + "，请核实并退款。");
        }
        log.error("Payment mismatch on order {} (status now {}): {}", o.getOrderNo(), o.getStatus(), detail);
    }

    /** Called by PaymentService after a refund succeeded (row locked). */
    public void onRefunded(ShopOrder o) {
        if (!o.getStatus().isRefundable()) {
            return;
        }
        if (o.isStockReserved()) {
            // Not shipped yet: goods are still in the warehouse.
            releaseStock(o);
        }
        o.setStatus(OrderStatus.REFUNDED);
        o.appendAdminNote("[系统] 已退款 " + DateTimeFormatter.ISO_INSTANT.format(Instant.now()));
    }

    private void holdForReview(ShopOrder o, String note) {
        o.setStatus(OrderStatus.PAYMENT_REVIEW);
        o.setPaidAt(Instant.now());
        o.appendAdminNote("[系统] " + note);
    }

    /** Undoes a cancellation because money arrived; returns whether the stock could be reserved again. */
    private boolean reopenCancelled(ShopOrder o) {
        boolean reserved = reserveAgain(o);
        o.setStockReserved(reserved);
        o.setCancelledAt(null);
        o.setCancelReason(null);
        o.setPaidAt(Instant.now());
        return reserved;
    }

    private void releaseStock(ShopOrder o) {
        if (!o.isStockReserved()) {
            return;
        }
        for (OrderItem item : o.getItems()) {
            variants.increaseStock(item.getVariantId(), item.getQuantity());
        }
        o.setStockReserved(false);
    }

    private boolean reserveAgain(ShopOrder o) {
        List<OrderItem> done = new ArrayList<>();
        for (OrderItem item : o.getItems()) {
            if (variants.decreaseStock(item.getVariantId(), item.getQuantity()) == 0) {
                done.forEach(d -> variants.increaseStock(d.getVariantId(), d.getQuantity()));
                return false;
            }
            done.add(item);
        }
        return true;
    }

    // ===================== admin side =====================

    @Transactional(readOnly = true)
    public Page<ShopOrder> adminSearch(String q, OrderStatus status, Pageable pageable) {
        Specification<ShopOrder> spec = (root, query, cb) -> cb.conjunction();
        if (StringUtils.hasText(q)) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("orderNo")), like),
                    cb.like(cb.lower(root.get("email")), like)));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return orders.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public ShopOrder get(Long id) {
        return orders.findById(id).orElseThrow(() -> new NotFoundException("订单不存在"));
    }

    @Transactional
    public void ship(Long id, String carrier, String trackingNo) {
        ShopOrder o = lock(id);
        if (o.getStatus() != OrderStatus.PAID && o.getStatus() != OrderStatus.SHIPPED) {
            throw new BusinessException("只有已支付的订单可以发货");
        }
        if (!StringUtils.hasText(carrier) || !StringUtils.hasText(trackingNo)) {
            throw new BusinessException("请填写物流公司和运单号");
        }
        o.setCarrier(carrier.trim());
        o.setTrackingNo(trackingNo.trim());
        if (o.getStatus() == OrderStatus.PAID) {
            o.setStatus(OrderStatus.SHIPPED);
            o.setShippedAt(Instant.now());
            o.setStockReserved(false); // the goods have left the warehouse
            // Only the first shipment emails the customer; correcting the tracking number later does not.
            emails.enqueue(o, OrderEmailKind.ORDER_SHIPPED);
        }
    }

    @Transactional
    public void complete(Long id) {
        ShopOrder o = lock(id);
        if (o.getStatus() != OrderStatus.SHIPPED) {
            throw new BusinessException("只有已发货的订单可以标记完成");
        }
        o.setStatus(OrderStatus.COMPLETED);
        o.setCompletedAt(Instant.now());
    }

    /** Admin accepts a payment held for review: the order becomes a normal paid order, ready to ship. */
    @Transactional
    public void confirmPayment(Long id) {
        ShopOrder o = lock(id);
        if (o.getStatus() != OrderStatus.PAYMENT_REVIEW) {
            throw new BusinessException("只有待核对款项的订单可以确认收款");
        }
        if (!o.isStockReserved()) {
            if (!reserveAgain(o)) {
                throw new BusinessException("库存不足，无法确认收款。请先补货，或直接退款。");
            }
            o.setStockReserved(true);
        }
        o.setStatus(OrderStatus.PAID);
        emails.enqueue(o, OrderEmailKind.ORDER_CONFIRMED);
        o.appendAdminNote("[系统] 管理员已确认收款 " + DateTimeFormatter.ISO_INSTANT.format(Instant.now()));
    }

    @Transactional
    public void cancelByAdmin(Long id, String reason) {
        ShopOrder o = lock(id);
        if (o.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("只能取消待支付订单；已支付订单请使用退款");
        }
        cancel(o, StringUtils.hasText(reason) ? "Admin: " + reason.trim() : "Cancelled by admin");
    }

    @Transactional
    public void updateAdminNote(Long id, String note) {
        ShopOrder o = lock(id);
        o.setAdminNote(StringUtils.hasText(note) ? note.trim() : null);
    }

    @Transactional(readOnly = true)
    public DashboardStats dashboard() {
        Instant now = Instant.now();
        Instant startOfDay = LocalDate.now(zone).atStartOfDay(zone).toInstant();
        Instant since30d = now.minus(Duration.ofDays(30));
        return new DashboardStats(
                orders.countByStatus(OrderStatus.PENDING_PAYMENT),
                orders.countByStatus(OrderStatus.PAID),
                orders.countByStatus(OrderStatus.PAYMENT_REVIEW),
                orders.countByCreatedAtGreaterThanEqual(startOfDay),
                orders.countPaidSince(since30d, REVENUE_STATUSES),
                orders.sumRevenueSince(since30d, REVENUE_STATUSES),
                orders.findTop10ByOrderByCreatedAtDesc());
    }

    private ShopOrder lock(Long id) {
        return orders.findForUpdateById(id).orElseThrow(() -> new NotFoundException("订单不存在"));
    }

    // ===================== helpers =====================

    /**
     * GS + UTC timestamp to the second + 6 random digits. The unique index on order_no is the real guard;
     * the existence check makes hitting it (which would fail the checkout) practically impossible.
     */
    static String newOrderNo(Instant now) {
        return "GS" + NO_FORMAT.format(now) + String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    private String unusedOrderNo(Instant now) {
        for (int i = 0; i < 5; i++) {
            String candidate = newOrderNo(now);
            if (!orders.existsByOrderNo(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not allocate an order number");
    }

    private static String newToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String trimToNull(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
