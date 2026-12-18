package com.example.nt118r12.seller;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.R;
import com.example.nt118r12.adapters.SellerOrderAdapter;
import com.example.nt118r12.models.Order;
import com.google.android.material.tabs.TabLayout;
import java.util.ArrayList;
import java.util.List;

public class SellerOrdersActivity extends SellerScreen {
    private final String[] states = {"PENDING","CONFIRMED","SHIPPING","COMPLETED","CANCELLED"};
    private final List<Order> shown = new ArrayList<>();
    private List<Order> orders;
    private SellerOrderAdapter adapter;
    private TextView title;
    private EditText search;
    private int tab;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup(R.layout.activity_seller_orders,R.id.nav_account);
        tab = state==null ? getIntent().getIntExtra("tab",0) : state.getInt("tab");
        TabLayout tabs = findViewById(R.id.tab_layout_orders);
        title = text((android.view.View)tabs.getParent(),0);
        search = findViewById(R.id.et_search_orders);
        search(search,this::filter);
        for (String label : new String[]{"Mới","Chờ giao","Đang giao","Hoàn thành","Đã hủy"})
            tabs.addTab(tabs.newTab().setText(label));
        tabs.selectTab(tabs.getTabAt(tab));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            public void onTabSelected(TabLayout.Tab selected) {tab=selected.getPosition(); filter();}
            public void onTabUnselected(TabLayout.Tab t) {}
            public void onTabReselected(TabLayout.Tab t) {load();}
        });
        RecyclerView list = findViewById(R.id.rv_seller_orders);
        adapter = new SellerOrderAdapter(shown,o -> startActivity(new Intent(this,OrderDetailsActivity.class)
                .putExtra(OrderDetailsActivity.EXTRA_ORDER,o.id)),o -> change(o,false,result -> load()),
                o -> change(o,true,result -> load()));
        list.setAdapter(adapter);
    }

    void load() {
        orders = null;
        shown.clear();
        adapter.notifyDataSetChanged();
        fetch(api.sellerOrders(),title,rows -> {orders=rows; filter();});
    }

    private void filter() {
        if (orders==null) return;
        String q = fold(search.getText().toString());
        shown.clear();
        for (Order o : orders) if (states[tab].equals(o.status) &&
                fold("#"+o.id+" "+o.buyerName+" "+o.recipientName+" "+o.recipientPhone).contains(q)) shown.add(o);
        title.setText(shown.isEmpty() ? "Chưa có đơn hàng" : "Đơn hàng ("+shown.size()+")");
        adapter.notifyDataSetChanged();
    }

    protected void onSaveInstanceState(Bundle state) {
        state.putInt("tab",tab);
        super.onSaveInstanceState(state);
    }
}
