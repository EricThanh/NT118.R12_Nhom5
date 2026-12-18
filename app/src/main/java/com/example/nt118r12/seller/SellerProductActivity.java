package com.example.nt118r12.seller;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.AccountDialog;
import com.example.nt118r12.R;
import com.example.nt118r12.adapters.SellerProductAdapter;
import com.example.nt118r12.models.Product;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class SellerProductActivity extends SellerScreen {
    private SellerProductAdapter adapter;
    private List<Product> all = new ArrayList<>();
    private final List<Product> shown = new ArrayList<>();
    private TextView[] tabs;
    private EditText search;
    private int tab, sort;
    private boolean ready;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup(R.layout.activity_seller_product,R.id.nav_cart);
        tab = state==null ? getIntent().getIntExtra("tab",0) : state.getInt("tab");
        sort = state==null ? 0 : state.getInt("sort");
        adapter = new SellerProductAdapter(shown,p -> startActivity(new Intent(this,AddProductActivity.class)
                .putExtra("id",p.id)),this::actions);
        RecyclerView list = findViewById(R.id.rv_seller_products);
        list.setAdapter(adapter);
        search = findViewById(R.id.et_search_products);
        search(search,this::filter);
        tabs = new TextView[]{findViewById(R.id.tab_all),findViewById(R.id.tab_active),
                findViewById(R.id.tab_out_of_stock),findViewById(R.id.tab_hidden)};
        tabs[0].setText("Tất cả");
        for (int i=0;i<tabs.length;i++) {
            int index = i;
            tabs[i].setOnClickListener(v -> {tab=index; filter();});
        }
        findViewById(R.id.btn_add_product).setOnClickListener(v -> startActivity(new Intent(this,AddProductActivity.class)));
        findViewById(R.id.btn_filter).setOnClickListener(this::options);
    }

    private void options(View anchor) {
        PopupMenu menu = new PopupMenu(this,anchor);
        String[] labels = {"Mới nhất","Giá tăng","Giá giảm","Tồn kho thấp","Quản lý mã giảm giá"};
        for (int i=0;i<labels.length;i++) menu.getMenu().add(0,i,0,labels[i]);
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId()==4) new VoucherManager(this,anchor).show();
            else {sort=item.getItemId(); filter();}
            return true;
        });
        menu.show();
    }

    protected void onSaveInstanceState(Bundle state) {
        state.putInt("tab",tab);
        state.putInt("sort",sort);
        super.onSaveInstanceState(state);
    }

    void load() {
        ready = false;
        fetch(api.sellerProducts(),tabs[0],data -> {
            all = data;
            ready = true;
            filter();
        });
    }

    private void filter() {
        if (!ready) return;
        tabs[0].setText("Tất cả ("+all.size()+")");
        for (int i=0;i<tabs.length;i++) {
            boolean selected = i==tab;
            tabs[i].setBackgroundResource(selected ? R.drawable.seller_bg_tab_selected : R.drawable.seller_bg_tab);
            tabs[i].setTextColor(ContextCompat.getColor(this,selected ? R.color.white : R.color.seller_gray_text));
            tabs[i].setTypeface(ResourcesCompat.getFont(this,selected ? R.font.montserrat_semibold : R.font.montserrat_bold));
        }
        String q = fold(search.getText().toString());
        shown.clear();
        for (Product p : all) {
            int status = p.isActive==0 ? 3 : p.stockQuantity==0 ? 2 : 1;
            if ((tab==0 || status==tab) && fold(p.getName()+" "+p.categoryName).contains(q)) shown.add(p);
        }
        if (sort==1) shown.sort(Comparator.comparingDouble(Product::getPrice));
        if (sort==2) shown.sort(Comparator.comparingDouble(Product::getPrice).reversed());
        if (sort==3) shown.sort(Comparator.comparingInt(p -> p.stockQuantity));
        text(((View)findViewById(R.id.btn_add_product).getParent()),0).setText(shown.isEmpty() ? "Không có sản phẩm" : "Sản phẩm");
        adapter.notifyDataSetChanged();
    }

    private void actions(Product p) {
        AccountDialog form = dialog(p.getName());
        if (p.ordered!=0) form.note("Sản phẩm đã có đơn hàng nên không thể xóa.");
        form.submit(p.isActive==1 ? "Ẩn sản phẩm" : "Đăng bán lại",data ->
                api.editProduct(p.id,Collections.singletonMap("isActive",p.isActive==0)),result -> load());
        if (p.ordered==0) form.action("Xóa sản phẩm",false,() -> {
            form.dismiss();
            AccountDialog confirm = dialog("Xóa "+p.getName()+"?");
            confirm.note("Sản phẩm sẽ bị xóa cả khỏi danh sách yêu thích và lịch sử xem.");
            confirm.submit("Xóa",data -> api.deleteProduct(p.id),result -> load());
            confirm.show();
        });
        form.show();
    }
}
