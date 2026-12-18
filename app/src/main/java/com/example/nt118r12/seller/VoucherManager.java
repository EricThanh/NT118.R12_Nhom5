package com.example.nt118r12.seller;

import android.view.View;
import com.example.nt118r12.AccountDialog;
import com.example.nt118r12.Catalog;
import com.example.nt118r12.MoneyUtil;
import com.example.nt118r12.models.Order;
import com.example.nt118r12.network.Api;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

final class VoucherManager {
    private final SellerScreen screen;
    private final Api api;
    private final View anchor;

    VoucherManager(SellerScreen screen, View anchor) {
        this.screen = screen;
        this.api = screen.api;
        this.anchor = anchor;
    }

    void show() {
        if (!anchor.isEnabled()) return;
        anchor.setEnabled(false);
        Catalog.request(screen,anchor,api.sellerVouchers(),list -> {
            anchor.setEnabled(true);
            AccountDialog dialog = screen.dialog("Mã giảm giá");
            dialog.action("Tạo mã giảm giá",true,() -> {dialog.dismiss(); edit(null);});
            if (list.isEmpty()) dialog.note("Cửa hàng chưa có mã giảm giá.");
            for (Api.Voucher v : list) {
                boolean expired = v.expiresAt.compareTo(utc(new Date()))<=0;
                String state = v.isActive==0 ? "Đã tắt" : expired ? "Hết hạn" : "Đang bật";
                dialog.action(v.code+" · "+MoneyUtil.vnd(v.discountAmount)+" · "+state,false,() -> {
                    dialog.dismiss();
                    edit(v);
                });
                dialog.note("Đơn từ "+MoneyUtil.vnd(v.minOrderAmount)+" · Hạn "+Order.time(v.expiresAt));
            }
            dialog.show();
        },() -> anchor.setEnabled(true),this::show);
    }

    private String utc(Date date) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",Locale.ROOT);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(date);
    }

    private String expiry(String input) {
        SimpleDateFormat format = new SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.ROOT);
        format.setLenient(false);
        try {
            Date date = format.parse(input);
            if (date != null && format.format(date).equals(input)) return utc(date);
        } catch (java.text.ParseException ignored) {}
        throw new IllegalArgumentException("Nhập hạn dùng theo dạng ngày/tháng/năm giờ:phút.");
    }

    private long amount(String raw) {
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Nhập số tiền nguyên đồng, không dùng dấu phân cách.");
        }
    }

    private void edit(Api.Voucher v) {
        boolean locked = v != null && v.used==1;
        AccountDialog form = screen.dialog(v==null ? "Tạo mã giảm giá" : "Quản lý mã "+v.code);
        if (locked) form.note("Mã đã có đơn hàng. Mức giảm được giữ ở "+MoneyUtil.vnd(v.discountAmount)+".");
        else {
            form.field("code","Mã giảm giá",v==null ? "" : v.code);
            form.field("discountAmount","Mức giảm (đ)",v==null ? "" : String.valueOf(v.discountAmount));
        }
        form.note("Giá trị đơn tối thiểu (đ)");
        form.field("minimum","Đơn tối thiểu",v==null ? "0" : String.valueOf(v.minOrderAmount));
        form.note("Hết hạn (dd/MM/yyyy HH:mm)");
        form.field("expires","Ngày và giờ",v==null ? "" : Order.time(v.expiresAt));
        form.submit("Lưu",data -> {
            Map<String,Object> values = new HashMap<>();
            if (!locked) {
                values.put("code",data.get("code"));
                values.put("discountAmount",amount(data.get("discountAmount")));
            }
            values.put("minOrderAmount",amount(data.get("minimum")));
            values.put("expiresAt",v!=null && Order.time(v.expiresAt).equals(data.get("expires"))
                    ? v.expiresAt : expiry(data.get("expires")));
            return v==null ? api.createVoucher(values) : api.editVoucher(v.id,values);
        },result -> show());
        if (v!=null) {
            form.submit(v.isActive==1 ? "Tắt mã" : "Bật mã",data ->
                    api.editVoucher(v.id,Collections.singletonMap("isActive",v.isActive==0)),result -> show());
            if (!locked) form.action("Xóa mã",false,() -> {
                form.dismiss();
                AccountDialog confirm = screen.dialog("Xóa mã "+v.code+"?");
                confirm.submit("Xóa",data -> api.deleteVoucher(v.id),result -> show());
                confirm.show();
            });
        }
        form.show();
    }
}
