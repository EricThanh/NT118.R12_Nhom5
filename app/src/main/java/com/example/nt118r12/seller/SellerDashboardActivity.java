package com.example.nt118r12.seller;

import android.content.Intent;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import com.example.nt118r12.MoneyUtil;
import com.example.nt118r12.R;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;

public class SellerDashboardActivity extends SellerScreen {
    private int week;
    private ViewGroup panel;
    private TextView period;
    private final String[] periods = {"Tuần này","Tuần trước","2 tuần trước","3 tuần trước"};

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup(R.layout.activity_seller_dashboard,R.id.nav_wishlist);
        week = state==null ? 0 : state.getInt("week");
        View button = findViewById(R.id.btn_period);
        period = text(button,0);
        button.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(this,v);
            for (int i=0;i<periods.length;i++) menu.getMenu().add(0,i,0,periods[i]);
            menu.setOnMenuItemClickListener(item -> {
                week = item.getItemId();
                load();
                return true;
            });
            menu.show();
        });
        TextView all = findViewById(R.id.tv_see_all);
        panel = (ViewGroup)all.getParent().getParent();
        panel.setVisibility(View.INVISIBLE);
        all.setPaintFlags(all.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        all.setOnClickListener(v -> startActivity(new Intent(this,SellerProductActivity.class)));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putInt("week",week);
        super.onSaveInstanceState(state);
    }

    void load() {
        panel.setVisibility(View.INVISIBLE);
        fetch(api.dashboard(-week),period,this::render);
    }

    private void render(Api.Dashboard d) {
        period.setText(periods[week]);
        panel.setVisibility(View.VISIBLE);
        ViewGroup revenue = group(panel,0);
        text(group(revenue,0),1).setText(MoneyUtil.vnd(d.revenue));
        ViewGroup bars = group(revenue,1);
        long max = d.days.stream().mapToLong(day -> day.amount).max().orElse(0);
        int height = bars.getLayoutParams().height;
        for (int i=0;i<7;i++) {
            Api.Day day = d.days.get(i);
            View bar = bars.getChildAt(i);
            ViewGroup.LayoutParams params = bar.getLayoutParams();
            params.height = day.amount==0 ? 0 : Math.max(1,Math.round(height*(float)day.amount/max));
            bar.setLayoutParams(params);
            bar.setBackgroundResource(day.amount==max && max>0 ? R.drawable.seller_bg_bar_active : R.drawable.seller_bg_bar);
            String date = day.date.substring(8)+"/"+day.date.substring(5,7)+"/"+day.date.substring(0,4);
            String value = date+" · "+MoneyUtil.vnd(day.amount);
            View.OnClickListener show = v -> Toast.makeText(this,value,Toast.LENGTH_SHORT).show();
            bar.setContentDescription(value);
            bar.setOnClickListener(show);
            group(revenue,2).getChildAt(i).setOnClickListener(show);
        }
        int[] counts = {d.pending,d.confirmed,d.weekOrders,d.outOfStock};
        for (int i=0;i<4;i++) text(group(group(panel,1+i/2),i%2),1).setText(String.valueOf(counts[i]));
        text(group(panel,3),0).setText(d.best.isEmpty() ? "Chưa có lượt bán" : "Bán chạy nhất");
        for (int i=0;i<2;i++) {
            ViewGroup card = group(panel,4+i);
            card.setVisibility(i<d.best.size() ? View.VISIBLE : View.GONE);
            if (i>=d.best.size()) continue;
            Product p = d.best.get(i);
            text(group(card,2),0).setText(p.getName());
            text(group(card,2),1).setText("Đã bán "+p.sold);
            text(card,3).setText(MoneyUtil.vnd(p.gross));
            card.setOnClickListener(v -> startActivity(new Intent(this,AddProductActivity.class).putExtra("id",p.id)));
        }
    }
}
