package com.globalshop.order;

import java.math.BigDecimal;
import java.util.List;

public record DashboardStats(
        long pendingPayment,
        long toShip,
        long paymentReview,
        long ordersToday,
        long paidOrders30d,
        BigDecimal revenue30d,
        List<ShopOrder> recentOrders) {
}
