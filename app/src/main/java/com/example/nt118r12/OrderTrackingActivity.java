package com.example.nt118r12;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.example.nt118r12.models.CartItem;
import com.example.nt118r12.models.Order;
import com.example.nt118r12.network.Network;

public class OrderTrackingActivity extends AppCompatActivity {
    public static final String EXTRA_ORDER_ID = "ORDER_ID";
    private TextView title, pay;
    private ViewGroup content;

    private ViewGroup group(ViewGroup parent,int index) {
        return (ViewGroup)parent.getChildAt(index);
    }

    private TextView text(ViewGroup parent,int index) {
        return (TextView)parent.getChildAt(index);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_order_tracking);
        CustomerOrdersActivity.applySystemBarInsets(findViewById(R.id.root));
        findViewById(R.id.ivBack).setOnClickListener(v -> finish());
        title = findViewById(R.id.tvHeaderTitle);
        pay = findViewById(R.id.btnReceived);
        ViewGroup tracking = (ViewGroup)findViewById(R.id.tvTrackingCode).getParent();
        ViewGroup card = (ViewGroup)tracking.getParent();
        content = (ViewGroup)card.getParent();
        card.setVisibility(View.GONE);
        content.setVisibility(View.INVISIBLE);
        findViewById(R.id.btnContactSeller).setEnabled(false);
        title.post(this::load);
    }

    private void load() {
        if (isFinishing() || isDestroyed()) return;
        long id = getIntent().getLongExtra(EXTRA_ORDER_ID,0);
        title.setText("Đang tải…");
        Catalog.request(this,title,Network.get(this).api.order(id),this::render,
                () -> title.setText("Không tải được đơn"),this::load);
    }

    private void chooseReview(Order order) {
        AccountDialog menu = new AccountDialog(this,this,"Đánh giá đơn #"+order.id);
        for (CartItem item : order.items) {
            String status = item.reviewRating==null ? "Chưa đánh giá" : item.reviewRating+" sao · Sửa";
            menu.action(item.name+" · Cỡ "+item.size+"\n"+status,false,() -> {
                menu.dismiss();
                editReview(order,item);
            });
        }
        menu.show("Đóng");
    }

    private void editReview(Order order, CartItem item) {
        AccountDialog form = new AccountDialog(this,this,item.name+" · Cỡ "+item.size);
        if (item.reviewedAt!=null) form.note("Lần đánh giá gần nhất "+Order.time(item.reviewedAt));
        int[] rating = {0};
        form.rating(item.reviewRating,value -> rating[0]=value);
        form.field("reviewText","Nhận xét (không bắt buộc)",item.reviewText);
        form.submit("Lưu đánh giá",data -> {
            if (rating[0]<1) throw new IllegalArgumentException("Vui lòng chọn số sao.");
            java.util.Map<String,Object> body = new java.util.HashMap<>();
            body.put("reviewRating",rating[0]);
            body.put("reviewText",data.get("reviewText"));
            return Network.get(this).api.review(item.id,body);
        },result -> {
            item.reviewRating = result.reviewRating;
            item.reviewText = result.reviewText;
            item.reviewedAt = result.reviewedAt;
            render(order);
            android.widget.Toast.makeText(this,"Đã lưu đánh giá",android.widget.Toast.LENGTH_SHORT).show();
            if (order.items.size()>1) chooseReview(order);
        });
        form.show();
    }

    private void render(Order order) {
        title.setText("Đơn #"+order.id);
        content.setVisibility(View.VISIBLE);
        ViewGroup timeline = group(content,1);
        text(timeline,0).setText("Trạng thái đơn hàng · "+order.label());
        boolean cancelled = "CANCELLED".equals(order.status);
        int steps = cancelled ? 2 : "COMPLETED".equals(order.status) ? 4 :
                "SHIPPING".equals(order.status) ? 3 : "CONFIRMED".equals(order.status) ? 2 : 1;
        String[] labels = {"Đặt hàng thành công",cancelled ? "Đã hủy" : "Người bán đã xác nhận","Đang giao hàng","Hoàn thành"};
        for (int i=1;i<timeline.getChildCount();i++) {
            ViewGroup row = group(timeline,i);
            row.setVisibility(i<=steps ? View.VISIBLE : View.GONE);
            if (i>steps) continue;
            ViewGroup marker = group(row,0);
            marker.getChildAt(1).setVisibility(i==steps ? View.INVISIBLE : View.VISIBLE);
            ViewGroup info = group(row,1);
            text(info,0).setText(labels[i-1]);
            String time = i==1 ? order.createdAt : i==4 ? order.completedAt : null;
            text(info,1).setVisibility(time==null ? View.GONE : View.VISIBLE);
            text(info,1).setText(Order.time(time));
            if (info.getChildCount()>2) info.getChildAt(2).setVisibility(View.GONE);
        }
        ViewGroup address = group(group(content,2),1);
        text(address,1).setText(order.recipientName+" · "+order.recipientPhone);
        text(address,2).setText(order.addressText);
        ViewGroup products = group(content,3);
        CartItem first = order.items.get(0);
        Catalog.photo((ImageView)products.getChildAt(0),first.product());
        ViewGroup info = group(products,1);
        text(info,0).setText(order.shopName);
        StringBuilder lines = new StringBuilder();
        for (CartItem item : order.items) {
            lines.append(item.name).append(" · Cỡ ").append(item.size).append(" ×").append(item.quantity)
                    .append("\n").append(MoneyUtil.vnd(item.price)).append(" / sản phẩm\n");
        }
        if (order.discount>0) lines.append(order.code).append(" · Giảm ").append(MoneyUtil.vnd(order.discount)).append("\n");
        lines.append("COD".equals(order.paymentMethod) ? "Thanh toán khi nhận hàng" : "Thanh toán mô phỏng");
        lines.append(order.paid ? " · Đã thanh toán" : " · Chưa thanh toán");
        text(info,1).setText(lines.toString());
        text(products,2).setText(MoneyUtil.vnd(order.totalAmount));
        findViewById(R.id.btnContactSeller).setEnabled(true);
        findViewById(R.id.btnContactSeller).setOnClickListener(v -> {
            AccountDialog dialog = new AccountDialog(this,this,order.shopName);
            dialog.note("Đơn #"+order.id+" · "+order.label()+"\nChưa có kênh liên hệ trực tiếp với cửa hàng.");
            dialog.show();
        });
        if ("COMPLETED".equals(order.status)) {
            pay.setText(order.items.stream().allMatch(i -> i.reviewRating!=null) ? "Sửa đánh giá" : "Đánh giá");
            pay.setEnabled(true);
            pay.setBackgroundResource(R.drawable.bg_btn_primary);
            pay.setOnClickListener(v -> chooseReview(order));
            return;
        }
        pay.setText(order.canPay() ? "Thanh toán" : "Đã nhận hàng");
        pay.setEnabled(order.canPay());
        pay.setBackgroundResource(order.canPay() ? R.drawable.bg_btn_primary : R.drawable.bg_btn_disabled);
        pay.setOnClickListener(v -> Payment.show(this,order,this::render));
    }
}
