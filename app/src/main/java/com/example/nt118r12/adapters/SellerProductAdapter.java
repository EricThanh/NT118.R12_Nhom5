package com.example.nt118r12.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.Catalog;
import com.example.nt118r12.MoneyUtil;
import com.example.nt118r12.R;
import com.example.nt118r12.models.Product;
import java.util.List;
import java.util.function.Consumer;

public class SellerProductAdapter extends RecyclerView.Adapter<SellerProductAdapter.Holder> {
    private final List<Product> items;
    private final Consumer<Product> edit, actions;

    public SellerProductAdapter(List<Product> items,Consumer<Product> edit,Consumer<Product> actions) {
        this.items = items;
        this.edit = edit;
        this.actions = actions;
    }

    static class Holder extends RecyclerView.ViewHolder {
        Holder(View row) { super(row); }
        TextView text(int id) { return itemView.findViewById(id); }
    }

    @NonNull
    public Holder onCreateViewHolder(@NonNull ViewGroup parent,int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_seller_product,parent,false));
    }

    public void onBindViewHolder(@NonNull Holder h,int index) {
        Product p = items.get(index);
        h.text(R.id.tv_seller_product_name).setText(p.getName());
        h.text(R.id.tv_seller_product_price).setText(MoneyUtil.vnd(p.getPrice()));
        h.text(R.id.tv_seller_product_stock).setText("Kho: "+p.stockQuantity);
        h.text(R.id.tv_seller_product_status).setText(p.isActive==0 ? "Đã ẩn" : p.stockQuantity==0 ? "Hết hàng" : "Đang bán");
        Catalog.photo((ImageView)((ViewGroup)h.itemView).getChildAt(0),p);
        h.itemView.setOnClickListener(v -> edit.accept(p));
        h.itemView.findViewById(R.id.iv_seller_edit).setOnClickListener(v -> edit.accept(p));
        h.itemView.findViewById(R.id.iv_seller_delete).setOnClickListener(v -> actions.accept(p));
    }

    public int getItemCount() { return items.size(); }
}
