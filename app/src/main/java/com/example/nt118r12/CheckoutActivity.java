package com.example.nt118r12;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.adapters.CartAdapter;
import com.example.nt118r12.models.CartItem;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import java.util.ArrayList;
import java.util.List;

public class CheckoutActivity extends AppCompatActivity {
    private Api api;
    private Api.Bill bill;
    private TextView recipient, address, payment, total, place;
    private View addressRow, paymentRow;
    private RecyclerView list;
    private boolean online, busy;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_checkout);
        api = Network.get(this).api;
        online = state != null && state.getBoolean("online");
        CustomerOrdersActivity.applySystemBarInsets((View)findViewById(R.id.headerLayout).getParent());
        list = findViewById(R.id.rvOrderItems);
        list.setLayoutManager(new LinearLayoutManager(this));
        ViewGroup panel = (ViewGroup)list.getParent();
        addressRow = panel.getChildAt(0);
        paymentRow = panel.getChildAt(2);
        ViewGroup info = (ViewGroup)((ViewGroup)addressRow).getChildAt(0);
        recipient = (TextView)info.getChildAt(1);
        address = (TextView)info.getChildAt(2);
        payment = (TextView)((ViewGroup)((ViewGroup)paymentRow).getChildAt(0)).getChildAt(1);
        total = findViewById(R.id.tvTotalAmount);
        place = findViewById(R.id.btnPlaceOrder);
        recipient.setText("Đang tải…");
        address.setText("");
        total.setText("");
        place.setEnabled(false);
        findViewById(R.id.ivBack).setOnClickListener(v -> {if (!busy) finish();});
        addressRow.setOnClickListener(v -> chooseAddress());
        paymentRow.setOnClickListener(v -> {
            AccountDialog dialog = new AccountDialog(this,this,"Phương thức thanh toán");
            dialog.action("Thanh toán khi nhận hàng",!online,() -> {method(false); dialog.dismiss();});
            dialog.action("Thanh toán mô phỏng",online,() -> {method(true); dialog.dismiss();});
            dialog.show();
        });
        method(online);
        place.setOnClickListener(v -> {
            if (bill == null) preview();
            else if (bill.address == null) chooseAddress();
            else submit();
        });
    }

    private void method(boolean demo) {
        online = demo;
        payment.setText(demo ? "Thanh toán mô phỏng" : "Thanh toán khi nhận hàng");
    }

    private void chooseAddress() {
        startActivity(new Intent(this,DeliveryAddressActivity.class));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("online",online);
        super.onSaveInstanceState(state);
    }

    @Override
    protected void onResume() {
        super.onResume();
        place.post(() -> {if (!busy && !isFinishing() && !isDestroyed()) preview();});
    }

    private Api.Purchase data() {
        Api.Purchase data = new Api.Purchase();
        data.cartItemIds = getIntent().getLongArrayExtra("ids");
        data.voucherCodes = getIntent().getStringArrayExtra("codes");
        return data;
    }

    private void lock(boolean value) {
        busy = value;
        place.setEnabled(!value);
        addressRow.setEnabled(!value);
        paymentRow.setEnabled(!value);
        if (value) place.setText("Đang xử lý…");
    }

    private void preview() {
        if (busy) return;
        lock(true);
        Catalog.request(this,place,api.preview(data()),result -> {
            bill = result;
            lock(false);
            Api.Address a = bill.address;
            recipient.setText(a == null ? "Chưa có địa chỉ" : a.recipientName+" · "+a.recipientPhone);
            address.setText(a == null ? "Chạm để thêm địa chỉ giao hàng" : a.addressText);
            total.setText(MoneyUtil.vnd(bill.totalAmount));
            List<CartItem> rows = new ArrayList<>();
            for (Api.ShopBill shop : bill.shops) {
                rows.addAll(shop.items);
                CartItem last = rows.get(rows.size()-1);
                last.summary = (shop.code == null ? "" : shop.code+" · Giảm "+MoneyUtil.vnd(shop.discount)+"\n")
                        +"Tổng cửa hàng: "+MoneyUtil.vnd(shop.totalAmount);
            }
            list.setAdapter(new CartAdapter(rows,null,null));
            place.setText(a == null ? "Chọn địa chỉ" : "Đặt hàng");
        },this::failed,this::preview);
    }

    private void failed() {
        bill = null;
        lock(false);
        recipient.setText("Hãy kiểm tra lại đơn hàng");
        address.setText("");
        total.setText("");
        list.setAdapter(null);
        place.setText("Tải lại");
    }

    private void submit() {
        if (busy) return;
        Api.Purchase data = data();
        data.addressId = bill.address.id;
        data.quoteHash = bill.quoteHash;
        data.paymentMethod = online ? "ONLINE_DEMO" : "COD";
        lock(true);
        Catalog.request(this,place,api.place(data),orders -> {
            long[] ids = orders.stream().mapToLong(o -> o.id).toArray();
            startActivity(new Intent(this,SuccessActivity.class).putExtra("orders",ids)
                    .putExtra("online",online).putExtra("total",bill.totalAmount));
            finish();
        },this::failed,this::preview);
    }
}
