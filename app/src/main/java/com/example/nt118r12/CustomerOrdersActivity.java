package com.example.nt118r12;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.adapters.OrderAdapter;
import com.example.nt118r12.models.CartItem;
import com.example.nt118r12.models.Order;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import retrofit2.Call;

public class CustomerOrdersActivity extends AppCompatActivity {
    private final String[] states = {"","PENDING","SHIPPING","COMPLETED","CANCELLED"};
    private List<Order> orders = new ArrayList<>();
    private OrderAdapter adapter;
    private TextView empty;
    private TextView[] tabs;
    private int tab;
    private Api api;
    private Call<List<Order>> pending;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_customer_orders);
        applySystemBarInsets(findViewById(R.id.root));
        api = Network.get(this).api;
        findViewById(R.id.ivBack).setOnClickListener(v -> finish());
        empty = findViewById(R.id.tvEmpty);
        RecyclerView list = findViewById(R.id.rvOrders);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new OrderAdapter(this::details,this::action);
        list.setAdapter(adapter);
        tab = state == null ? 0 : state.getInt("tab");
        tabs = new TextView[]{findViewById(R.id.tabAll),findViewById(R.id.tabPending),
                findViewById(R.id.tabShipping),findViewById(R.id.tabDelivered),findViewById(R.id.tabCancelled)};
        for (int i=0;i<tabs.length;i++) {
            int index = i;
            tabs[i].setOnClickListener(v -> {tab=index; filter();});
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putInt("tab",tab);
        super.onSaveInstanceState(state);
    }

    @Override
    protected void onResume() {
        super.onResume();
        empty.post(this::load);
    }

    private void load() {
        if (isFinishing() || isDestroyed()) return;
        if (pending != null) pending.cancel();
        pending = api.orders();
        empty.setVisibility(View.VISIBLE);
        empty.setText("Đang tải đơn hàng…");
        adapter.setOrders(Collections.emptyList());
        Catalog.request(this,empty,pending,rows -> {
            pending = null;
            orders = rows;
            filter();
        },() -> {
            pending = null;
            orders.clear();
            empty.setText("Không tải được đơn hàng");
        },this::load);
    }

    private void filter() {
        if (pending != null) return;
        for (int i=0;i<tabs.length;i++) {
            tabs[i].setBackgroundResource(0);
            tabs[i].setTypeface(null,i==tab ? Typeface.BOLD : Typeface.NORMAL);
            tabs[i].setTextColor(ContextCompat.getColor(this,i==tab ? R.color.status_orange : R.color.text_primary));
        }
        List<Order> rows = new ArrayList<>();
        for (Order order : orders) if (tab==0 || states[tab].equals(order.status)) rows.add(order);
        adapter.setOrders(rows);
        empty.setText("Chưa có đơn hàng nào");
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void details(Order order) {
        startActivity(new Intent(this,OrderTrackingActivity.class).putExtra(OrderTrackingActivity.EXTRA_ORDER_ID,order.id));
    }

    private void action(Order order) {
        if (order.canPay()) {
            Payment.show(this,order,result -> load());
        } else if ("COMPLETED".equals(order.status)) {
            List<CartItem.Selection> items = new ArrayList<>();
            for (CartItem item : order.items) items.add(new CartItem.Selection(item.productId,item.size,item.quantity));
            AccountDialog dialog = new AccountDialog(this,this,"Mua lại đơn #"+order.id);
            dialog.note("Thêm các mặt hàng vào giỏ theo giá và tồn kho hiện tại?");
            dialog.submit("Thêm vào giỏ",data -> api.addBatch(Collections.singletonMap("items",items)), rows ->
                    Toast.makeText(this,"Đã thêm vào giỏ hàng",Toast.LENGTH_SHORT).show());
            dialog.show();
        } else details(order);
    }

    static void applySystemBarInsets(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }
}
