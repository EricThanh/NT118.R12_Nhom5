package com.example.nt118r12;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.example.nt118r12.network.Network;

public class SuccessActivity extends AppCompatActivity {
    private long[] ids;
    private int next;
    private TextView message;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_success);
        ids = getIntent().getLongArrayExtra("orders");
        if (ids == null || ids.length == 0) {finish(); return;}
        next = state == null ? 0 : state.getInt("next");
        message = findViewById(R.id.tvSuccessMessage);
        message.setText("Đã đặt "+ids.length+" đơn hàng\n"+MoneyUtil.vnd(getIntent().getLongExtra("total",0)));
        findViewById(R.id.btnContinueShopping).setOnClickListener(v -> {
            startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
        });
        findViewById(R.id.btnMyOrders).setOnClickListener(v -> {
            startActivity(new Intent(this,CustomerOrdersActivity.class));
            finish();
        });
        if (getIntent().getBooleanExtra("online",false)) message.post(this::payNext);
    }

    private void payNext() {
        if (next >= ids.length || isFinishing() || isDestroyed()) return;
        String summary = "Đã đặt "+ids.length+" đơn hàng\n"+MoneyUtil.vnd(getIntent().getLongExtra("total",0));
        message.setText("Đang kiểm tra thanh toán đơn #"+ids[next]+"…");
        Catalog.request(this,message,Network.get(this).api.order(ids[next]),order -> {
            message.setText(summary);
            if (order.canPay()) Payment.show(this,order,result -> advance());
            else advance();
        },() -> message.setText(summary),this::payNext);
    }

    private void advance() {
        next++;
        payNext();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putInt("next",next);
        super.onSaveInstanceState(state);
    }
}
