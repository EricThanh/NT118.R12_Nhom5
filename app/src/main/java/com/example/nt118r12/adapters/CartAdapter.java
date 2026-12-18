package com.example.nt118r12.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.Catalog;
import com.example.nt118r12.MoneyUtil;
import com.example.nt118r12.R;
import com.example.nt118r12.models.CartItem;
import java.util.List;
import java.util.Set;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.Holder> {
    public interface Listener {
        void change(CartItem item, int quantity);
        void select(CartItem item);
    }

    private final List<CartItem> rows;
    private final Set<Long> excluded;
    private final Listener listener;

    public CartAdapter(List<CartItem> rows, Set<Long> excluded, Listener listener) {
        this.rows = rows;
        this.excluded = excluded;
        this.listener = listener;
    }

    static class Holder extends RecyclerView.ViewHolder {
        Holder(View view) { super(view); }
    }

    @NonNull
    public Holder onCreateViewHolder(@NonNull ViewGroup parent,int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(listener == null ?
                R.layout.item_order_detail_product : R.layout.item_cart,parent,false));
    }

    public void onBindViewHolder(@NonNull Holder holder,int index) {
        CartItem item = rows.get(index);
        View row = holder.itemView;
        if (listener == null) {
            Catalog.photo(row.findViewById(R.id.iv_product_thumb),item.product());
            ((TextView)row.findViewById(R.id.tv_product_name)).setText(item.name);
            ((TextView)row.findViewById(R.id.tv_product_size)).setText("Cỡ "+item.size+" · "+item.shopName+(item.summary == null ? "" : "\n"+item.summary));
            ((TextView)row.findViewById(R.id.tv_product_price)).setText(MoneyUtil.vnd(item.price));
            ((TextView)row.findViewById(R.id.tv_product_quantity)).setText("×"+item.quantity);
            return;
        }
        boolean chosen = !excluded.contains(item.id);
        Catalog.photo(row.findViewById(R.id.ivProduct),item.product());
        String state = item.isActive==0 ? "Ngừng bán" : item.stockQuantity < item.quantity ? "Không đủ hàng" : item.shopName;
        ((TextView)row.findViewById(R.id.tvName)).setText((chosen ? "✓ " : "")+"Cỡ "+item.size+" · "+item.name+" · "+state);
        ((TextView)row.findViewById(R.id.tvPrice)).setText(MoneyUtil.vnd(item.price));
        ((TextView)row.findViewById(R.id.tvQuantity)).setText(String.valueOf(item.quantity));
        row.setOnClickListener(v -> listener.select(item));
        row.setOnLongClickListener(v -> {listener.change(item,0); return true;});
        row.findViewById(R.id.ivPlus).setOnClickListener(v -> listener.change(item,item.quantity+1));
        row.findViewById(R.id.ivMinus).setOnClickListener(v -> listener.change(item,item.quantity-1));
    }

    public int getItemCount() { return rows.size(); }
}
