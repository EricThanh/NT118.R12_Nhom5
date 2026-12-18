package com.example.nt118r12.seller;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.nt118r12.AccountDialog;
import com.example.nt118r12.Catalog;
import com.example.nt118r12.models.Order;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import java.util.Collections;
import java.util.Locale;
import java.util.function.Consumer;
import retrofit2.Call;

abstract class SellerScreen extends AppCompatActivity {
    Api api;
    View root;
    private Call<?> pending;

    void setup(int layout,int nav) {
        setContentView(layout);
        SellerUi.applyLightStatusBar(this);
        if (nav != 0) SellerNavHelper.setup(this,nav);
        root = findViewById(android.R.id.content);
        api = Network.get(this).api;
    }

    @Override
    protected void onResume() {
        super.onResume();
        root.post(() -> {
            if (!isFinishing() && !isDestroyed()) load();
        });
    }

    abstract void load();

    <T> void fetch(Call<T> call,TextView label,Consumer<T> done) {
        if (pending != null) pending.cancel();
        pending = call;
        label.setText("Đang tải…");
        Catalog.request(this,root,call,done,() -> label.setText("Không tải được dữ liệu"),this::load);
    }

    static ViewGroup group(View parent,int index) {
        return (ViewGroup)((ViewGroup)parent).getChildAt(index);
    }

    static TextView text(View parent,int index) {
        return (TextView)((ViewGroup)parent).getChildAt(index);
    }

    static String fold(String value) {
        return java.text.Normalizer.normalize(value.trim(),java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replace('đ','d');
    }

    void search(EditText field,Runnable filter) {
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable s) {filter.run();}
        });
    }

    AccountDialog dialog(String title) { return new AccountDialog(this,this,title); }

    void change(Order order,boolean cancel,Consumer<Order> done) {
        String target = cancel ? "CANCELLED" : order.nextStatus;
        if ((cancel && !order.canCancel) || target == null) return;
        String action = cancel ? "Hủy đơn" : order.actionLabel();
        AccountDialog form = dialog(action+" #"+order.id+"?");
        form.note(cancel ? "Số lượng của từng sản phẩm sẽ được hoàn về kho." :
                "Người mua sẽ nhận được thông báo khi trạng thái thay đổi.");
        form.submit(action,data -> api.transition(order.id,Collections.singletonMap("status",target)),result -> {
            Toast.makeText(this,"Đơn #"+result.id+" · "+result.label(),Toast.LENGTH_SHORT).show();
            done.accept(result);
        });
        form.show();
    }
}
