package com.example.nt118r12.seller;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.example.nt118r12.MoneyUtil;
import com.example.nt118r12.R;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;

public class SellerHomepageActivity extends SellerScreen {
    private ViewGroup panel;
    private TextView name;
    private com.example.nt118r12.NotificationCenter inbox;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup(R.layout.activity_seller_homepage,R.id.nav_home);
        ViewGroup header = (ViewGroup)findViewById(R.id.btn_notification).getParent();
        panel = (ViewGroup)header.getParent();
        name = text(header,1);
        text(group(panel,1),1).setText("—");
        TextView vouchers = text(group(panel,1),2);
        vouchers.setText("Quản lý mã giảm giá ›");
        vouchers.setOnClickListener(v -> new VoucherManager(this,vouchers).show());
        for (int i=0;i<3;i++) text(group(panel,2),i).setText("—");
        group(panel,5).setVisibility(View.GONE);
        group(panel,6).setVisibility(View.GONE);
        findViewById(R.id.btn_home_add_product).setOnClickListener(v ->
                startActivity(new Intent(this,AddProductActivity.class)));
        findViewById(R.id.btn_home_view_orders).setOnClickListener(v ->
                startActivity(new Intent(this,SellerOrdersActivity.class)));
        inbox = new com.example.nt118r12.NotificationCenter(findViewById(R.id.btn_notification),this,true);
        text(group(panel,1),1).setOnClickListener(v -> startActivity(new Intent(this,SellerDashboardActivity.class)));
    }

    void load() {
        inbox.refresh();
        fetch(api.dashboard(0),name,this::render);
    }

    private void render(Api.Dashboard data) {
        name.setText(data.shopName);
        text(group(panel,1),1).setText(MoneyUtil.vnd(data.todayRevenue));
        int[] counts = {data.pending,data.confirmed,data.outOfStock};
        String[] labels = {"Đơn mới","Cần giao","Hết hàng"};
        for (int i=0;i<counts.length;i++) {
            TextView stat = text(group(panel,2),i);
            String count = String.valueOf(counts[i]);
            SpannableString value = new SpannableString(count+"\n"+labels[i]);
            value.setSpan(new AbsoluteSizeSpan(24,true),0,count.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            stat.setText(value);
            int index = i;
            stat.setOnClickListener(v -> startActivity(new Intent(this,index==2 ? SellerProductActivity.class :
                    SellerOrdersActivity.class).putExtra("tab",index)));
        }
        text(panel,4).setText(data.lifetimeBest.isEmpty() ? "Chưa có sản phẩm bán ra" : "Sản phẩm bán chạy");
        for (int i=0;i<2;i++) {
            ViewGroup card = group(panel,5+i);
            card.setVisibility(i<data.lifetimeBest.size() ? View.VISIBLE : View.GONE);
            if (i>=data.lifetimeBest.size()) continue;
            Product p = data.lifetimeBest.get(i);
            ViewGroup info = group(card,1);
            text(info,0).setText(p.getName());
            text(info,1).setText(MoneyUtil.vnd(p.getPrice()));
            text(info,2).setText("Đã bán "+p.sold+" · Còn "+p.stockQuantity);
            card.setOnClickListener(v -> startActivity(new Intent(this,AddProductActivity.class).putExtra("id",p.id)));
        }
    }
}
