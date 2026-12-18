package com.example.nt118r12;

import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.nt118r12.models.Order;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import java.util.Collections;
import java.util.function.Consumer;

final class Payment {
    static void show(AppCompatActivity screen,Order order,Consumer<Order> done) {
        if (!order.canPay() || screen.isFinishing() || screen.isDestroyed()) return;
        Api api = Network.get(screen).api;
        AccountDialog dialog = new AccountDialog(screen,screen,"Thanh toán mô phỏng");
        dialog.note("Đơn #"+order.id+" · "+order.shopName+"\n"+MoneyUtil.vnd(order.totalAmount)
                +"\nKhông có giao dịch tiền thật. Nếu bỏ qua, bạn có thể thanh toán lại trong Đơn hàng của tôi.");
        Consumer<Order> response = result -> {
            Toast.makeText(screen,result.paid ? "Thanh toán thành công" : "Thanh toán thất bại. Đơn vẫn chờ xác nhận.",
                    Toast.LENGTH_LONG).show();
            done.accept(result);
        };
        dialog.submit("Mô phỏng thành công",data -> api.pay(order.id,Collections.singletonMap("success",true)),response);
        dialog.submit("Mô phỏng thất bại",data -> api.pay(order.id,Collections.singletonMap("success",false)),response);
        dialog.show();
    }
}
