package com.example.nt118r12.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.Catalog;
import com.example.nt118r12.MoneyUtil;
import com.example.nt118r12.R;
import com.example.nt118r12.models.CartItem;
import com.example.nt118r12.models.Order;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.Holder> {
    private List<Order> orders = new ArrayList<>();
    private final Consumer<Order> details, action;

    public OrderAdapter(Consumer<Order> details,Consumer<Order> action) {
        this.details = details;
        this.action = action;
    }

    public void setOrders(List<Order> rows) {
        orders = rows;
        notifyDataSetChanged();
    }

    static class Holder extends RecyclerView.ViewHolder {
        Holder(View view) {super(view);}
        TextView text(int id) {return itemView.findViewById(id);}
    }

    @NonNull
    public Holder onCreateViewHolder(@NonNull ViewGroup parent,int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_customer_order,parent,false));
    }

    public void onBindViewHolder(@NonNull Holder h,int index) {
        Order order = orders.get(index);
        CartItem first = order.items.get(0);
        h.text(R.id.tvOrderId).setText("Đơn #"+order.id);
        h.text(R.id.tvOrderDate).setText(Order.time(order.createdAt));
        h.text(R.id.tvStatus).setText(order.label());
        h.text(R.id.tvProductName).setText(first.name);
        h.text(R.id.tvProductMeta).setText("Cỡ "+first.size+" · ×"+first.quantity+" · "+order.shopName);
        h.text(R.id.tvProductPrice).setText(MoneyUtil.vnd(first.price));
        h.text(R.id.tvTotal).setText(MoneyUtil.vnd(order.totalAmount));
        Catalog.photo(h.itemView.findViewById(R.id.ivProduct),first.product());
        int count = order.items.size()-1;
        h.text(R.id.tvMoreItems).setVisibility(count>0 ? View.VISIBLE : View.GONE);
        h.text(R.id.tvMoreItems).setText("+"+count+" mặt hàng khác");
        boolean again = "COMPLETED".equals(order.status);
        boolean primary = again || order.canPay();
        TextView button = h.text(R.id.btnAction);
        button.setText(order.canPay() ? "Thanh toán" : again ? "Mua lại" : "Xem chi tiết");
        button.setBackgroundResource(primary ? R.drawable.bg_btn_primary : R.drawable.bg_btn_outline_primary);
        button.setTextColor(ContextCompat.getColor(button.getContext(),primary ? R.color.white : R.color.primary));
        h.itemView.setOnClickListener(v -> details.accept(order));
        button.setOnClickListener(v -> action.accept(order));
    }

    public int getItemCount() {return orders.size();}
}
