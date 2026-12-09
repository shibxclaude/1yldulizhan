package com.globalshop.order;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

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

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final DateTimeFormatter NO_FORMAT = DateTimeFormatter.ofPattern("yyMMddHHmmss").withZone(ZoneOffset.UTC);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final EnumSet<OrderStatus> REVENUE_STATUSES =
            EnumSet.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.COMPLETED);

    private final OrderRepository orders;
    private final ProductVariantRepository variants;
    private final CartService cartService;
    private final ApplicationEventPublisher events;
    private final Duration paymentTimeout;

    public OrderService(OrderRepository orders, ProductVariantRepository variants, CartService cartService,
                        ApplicationEventPublisher events, ShopProperties props) {
        this.orders = orders;
        this.variants = variants;
        this.cartService = cartService;
        this.events = events;
        this.paymentTimeout = props.order().paymentTimeout();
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
        order.setOrderNo(newOrderNo(now));
        order.setAccessToken(newToken());
        order.setUserId(userId);
        order.setEmail(form.getEmail().trim().toLowerCase(Locale.ROOT));
        order.setCurrency(view.currency());
        order.setShippingAddress(new ShippingAddress(
                form.getFullName().trim(), trimToNull(form.getPhone()), form.getLine1().trim(), trimToNull(form.getLine2()),
                form.getCity().trim(), trimToNull(form.getState()), form.getPostalCode().trim(), form.getCountry()));
        order.setCustomerNote(trimToNull(form.getNote()));
        order.setExpiresAt(now.plus(paymentTimeout));

        for (CartLine line : view.lines()) {
            if (variants.decreaseStock(line.variantId(), line.quantity()) == 0) {
                throw new BusinessException("Sorry, \"" + line.displayName() + "\" just sold out or has less stock than requested.");
            }
            order.addItem(new OrderItem(line.productId(), line.variantId(), line.sku(), line.productName(),
                    line.variantTitle(), line.imageUrl(), line.unitPrice(), line.quantity()));
        }
        order.setSubtotal(view.subtotal());
        order.setShippingFee(view.shipping());
        order.setDiscount(BigDecimal.ZERO.setScale(2));
        order.setTotal(view.total());
        ShopOrder saved = orders.save(order);
        log.info("Order {} placed: {} {} ({} items)", saved.getOrderNo(), saved.getTotal(), saved.getCurrency(), saved.getItemCount());
        return saved;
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
                cancel(o, "Payment timeout");
            }
        });
    }

    @Transactional(readOnly = true)
    public List<Long> expiredOrderIds(int limit) {
        return orders.findExpiredIds(OrderStatus.PENDING_PAYMENT, Instant.now(), PageRequest.of(0, limit));
    }

    /** Called by PaymentService (inside its transaction, with the order row locked) once money has been captured. */
    public void onPaymentSucceeded(ShopOrder o, String paymentRef) {
        Instant now = Instant.now();
        switch (o.getStatus()) {
            case PENDING_PAYMENT -> {
                o.setStatus(OrderStatus.PAID);
                o.setPaidAt(now);
                log.info("Order {} paid ({})", o.getOrderNo(), paymentRef);
            }
            case CANCELLED -> {
                // Payment arrived after the order timed out: try to re-reserve the stock.
                boolean reserved = reserveAgain(o);
                o.setStatus(OrderStatus.PAID);
                o.setPaidAt(now);
                o.setCancelledAt(null);
                o.setCancelReason(null);
                o.appendAdminNote(reserved
                        ? "[系统] 订单超时取消后收到付款，已重新锁定库存。"
                        : "[系统] 订单超时取消后收到付款，但库存不足，请人工补货或退款。");
                log.warn("Order {} paid after cancellation; stock re-reserved={}", o.getOrderNo(), reserved);
            }
            default -> {
                o.appendAdminNote("[系统] 检测到重复付款 " + paymentRef + "，请核实并退款。");
                log.warn("Duplicate payment {} for order {} in status {}", paymentRef, o.getOrderNo(), o.getStatus());
            }
        }
    }

    /** Called by PaymentService after a refund succeeded (row locked). */
    public void onRefunded(ShopOrder o) {
        if (!o.getStatus().isRefundable()) {
            return;
        }
        if (o.getStatus() == OrderStatus.PAID) {
            // Not shipped yet: goods are still in the warehouse.
            releaseStock(o);
        }
        o.setStatus(OrderStatus.REFUNDED);
        o.appendAdminNote("[系统] 已退款 " + DateTimeFormatter.ISO_INSTANT.format(Instant.now()));
    }

    private void releaseStock(ShopOrder o) {
        for (OrderItem item : o.getItems()) {
            variants.increaseStock(item.getVariantId(), item.getQuantity());
        }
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
        Instant startOfDay = LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant since30d = now.minus(Duration.ofDays(30));
        return new DashboardStats(
                orders.countByStatus(OrderStatus.PENDING_PAYMENT),
                orders.countByStatus(OrderStatus.PAID),
                orders.countByCreatedAtGreaterThanEqual(startOfDay),
                orders.countPaidSince(since30d, REVENUE_STATUSES),
                orders.sumRevenueSince(since30d, REVENUE_STATUSES),
                orders.findTop10ByOrderByCreatedAtDesc());
    }

    private ShopOrder lock(Long id) {
        return orders.findForUpdateById(id).orElseThrow(() -> new NotFoundException("订单不存在"));
    }

    // ===================== helpers =====================

    static String newOrderNo(Instant now) {
        return "GS" + NO_FORMAT.format(now) + String.format("%04d", RANDOM.nextInt(10_000));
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
