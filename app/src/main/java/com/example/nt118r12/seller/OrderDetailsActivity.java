package com.example.nt118r12.seller;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.AccountDialog;
import com.example.nt118r12.MoneyUtil;
import com.example.nt118r12.R;
import com.example.nt118r12.adapters.OrderItemAdapter;
import com.example.nt118r12.models.Order;

public class OrderDetailsActivity extends SellerScreen {
    public static final String EXTRA_ORDER = "EXTRA_ORDER";
    private TextView title,confirm,reject;
    private View content;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup(R.layout.activity_order_details,0);
        title = findViewById(R.id.tv_toolbar_title);
        confirm = findViewById(R.id.btn_confirm);
        reject = findViewById(R.id.btn_reject);
        content = (View)findViewById(R.id.tv_placed_date).getParent().getParent();
        content.setVisibility(View.INVISIBLE);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        ((View)findViewById(R.id.tv_shipping_fee).getParent()).setVisibility(View.GONE);
    }

    void load() {
        reject.setEnabled(false);
        confirm.setEnabled(false);
        fetch(api.sellerOrder(getIntent().getLongExtra(EXTRA_ORDER,0)),title,this::render);
    }

    private void label(int id,String value) {
        ((TextView)findViewById(id)).setText(value);
    }

    private void render(Order o) {
        content.setVisibility(View.VISIBLE);
        title.setText("Đơn hàng #"+o.id);
        label(R.id.tv_order_status,o.label());
        label(R.id.tv_placed_date,o.label()+" · "+Order.time(o.createdAt)+(o.completedAt==null ? "" :
                "\nHoàn thành "+Order.time(o.completedAt)));
        label(R.id.tv_buyer_name,o.recipientName);
        label(R.id.tv_buyer_phone,o.recipientPhone);
        label(R.id.tv_shipping_address,o.addressText);
        label(R.id.tv_payment_method,("COD".equals(o.paymentMethod) ? "Thanh toán khi nhận hàng" : "Thanh toán mô phỏng")
                +"\n"+(o.paid ? "Đã thu tiền" : "Chưa thu tiền"));
        label(R.id.tv_total_amount,MoneyUtil.vnd(o.totalAmount));
        label(R.id.tv_items_count_title,"Sản phẩm đã đặt ("+o.items.size()+")"+
                (o.code==null ? "" : "\n"+o.code+" · Giảm "+MoneyUtil.vnd(o.discount)));
        RecyclerView list = findViewById(R.id.rv_order_items);
        list.setAdapter(new OrderItemAdapter(o.items));
        findViewById(R.id.btn_message_buyer).setOnClickListener(v -> {
            AccountDialog form = dialog("Thông tin người mua");
            form.note(o.buyerName+"\nNgười nhận: "+o.recipientName+" · "+o.recipientPhone);
            form.show();
        });
        reject.setEnabled(o.canCancel);
        reject.setVisibility(o.canCancel ? View.VISIBLE : View.GONE);
        reject.setText("PENDING".equals(o.status) ? "Từ chối" : "Hủy đơn");
        reject.setOnClickListener(v -> change(o,true,this::render));
        confirm.setText(o.actionLabel());
        confirm.setEnabled(o.nextStatus!=null);
        confirm.setOnClickListener(v -> change(o,false,this::render));
    }
}
