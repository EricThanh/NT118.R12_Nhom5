package com.example.nt118r12.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.MoneyUtil;
import com.example.nt118r12.R;
import com.example.nt118r12.models.Order;
import java.util.List;
import java.util.function.Consumer;

public class SellerOrderAdapter extends RecyclerView.Adapter<SellerOrderAdapter.Holder> {
    private final List<Order> rows;
    private final Consumer<Order> details,advance,cancel;

    public SellerOrderAdapter(List<Order> rows,Consumer<Order> details,Consumer<Order> advance,Consumer<Order> cancel) {
        this.rows = rows;
        this.details = details;
        this.advance = advance;
        this.cancel = cancel;
    }

    static class Holder extends RecyclerView.ViewHolder {
        Holder(View item) {super(item);}
        TextView text(int id) {return itemView.findViewById(id);}
    }

    @NonNull
    public Holder onCreateViewHolder(@NonNull ViewGroup parent,int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_seller_order,parent,false));
    }

    public void onBindViewHolder(@NonNull Holder h,int index) {
        Order o = rows.get(index);
        h.text(R.id.tv_order_id).setText("#"+o.id);
        h.text(R.id.tv_order_date).setText(Order.time(o.createdAt));
        h.text(R.id.tv_buyer_name).setText(o.buyerName);
        h.text(R.id.tv_total_price).setText(MoneyUtil.vnd(o.totalAmount));
        h.itemView.setOnClickListener(v -> details.accept(o));
        h.text(R.id.btn_view_order_detail).setOnClickListener(v -> details.accept(o));
        h.itemView.findViewById(R.id.layout_order_actions).setVisibility(o.canCancel || o.nextStatus!=null ? View.VISIBLE : View.GONE);
        TextView reject = h.text(R.id.btn_reject_order);
        reject.setVisibility(o.canCancel ? View.VISIBLE : View.GONE);
        reject.setText("PENDING".equals(o.status) ? "Từ chối" : "Hủy đơn");
        reject.setOnClickListener(v -> cancel.accept(o));
        TextView confirm = h.text(R.id.btn_confirm_order);
        confirm.setEnabled(o.nextStatus!=null);
        confirm.setText(o.actionLabel());
        confirm.setOnClickListener(v -> advance.accept(o));
    }

    public int getItemCount() {return rows.size();}
}
