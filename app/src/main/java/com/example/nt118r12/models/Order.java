package com.example.nt118r12.models;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class Order {
    public long id, sellerId, totalAmount, discount;
    public String createdAt, completedAt, paymentMethod, status, shopName, code;
    public String recipientName, recipientPhone, addressText;
    public boolean paid, canCancel;
    public String buyerName, nextStatus;

    public String actionLabel() {
        if ("CONFIRMED".equals(nextStatus)) return "Xác nhận";
        if ("SHIPPING".equals(nextStatus)) return "Giao hàng";
        if ("COMPLETED".equals(nextStatus)) return "Hoàn thành";
        return canPay() ? "Chờ thanh toán" : label();
    }
    public List<CartItem> items;

    public String label() {
        switch (status) {
            case "CONFIRMED": return "Đã xác nhận";
            case "SHIPPING": return "Đang giao";
            case "COMPLETED": return "Đã giao";
            case "CANCELLED": return "Đã hủy";
            default: return "Chờ xác nhận";
        }
    }

    public boolean canPay() {
        return "ONLINE_DEMO".equals(paymentMethod) && "PENDING".equals(status);
    }

    public static String time(String utc) {
        if (utc == null) return "";
        SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",Locale.ROOT);
        parser.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            return new SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.ROOT).format(parser.parse(utc));
        } catch (java.text.ParseException e) {
            return "";
        }
    }
}
