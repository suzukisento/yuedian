package com.yuedian.common;

import java.util.Map;

public final class OrderStatus {

    public static final String PENDING_PAYMENT = "PENDING_PAYMENT";
    public static final String PAID = "PAID";
    public static final String ACCEPTED = "ACCEPTED";
    public static final String PREPARING = "PREPARING";
    public static final String READY = "READY";
    public static final String DELIVERING = "DELIVERING";
    public static final String COMPLETED = "COMPLETED";
    public static final String CANCELLED = "CANCELLED";
    public static final String REFUNDED = "REFUNDED";

    private static final Map<String, String> TEXTS = Map.of(
            PENDING_PAYMENT, "待支付",
            PAID, "待接单",
            ACCEPTED, "制作中",
            PREPARING, "制作中",
            READY, "待取餐",
            DELIVERING, "配送中",
            COMPLETED, "已完成",
            CANCELLED, "已取消",
            REFUNDED, "已退款"
    );

    private static final Map<String, String> HINTS = Map.of(
            PENDING_PAYMENT, "请在 15 分钟内完成支付",
            PAID, "已通知商家，等待商家接单",
            ACCEPTED, "商家正在为你精心制作",
            PREPARING, "商家正在为你精心制作",
            READY, "餐品已出餐，等待骑手取餐",
            DELIVERING, "骑手正在飞奔而来",
            COMPLETED, "订单已完成，感谢你的支持",
            CANCELLED, "订单已取消",
            REFUNDED, "退款已原路返回"
    );

    private OrderStatus() {
    }

    public static String text(String status) {
        return TEXTS.getOrDefault(status, status);
    }

    public static String hint(String status) {
        return HINTS.getOrDefault(status, "");
    }
}
