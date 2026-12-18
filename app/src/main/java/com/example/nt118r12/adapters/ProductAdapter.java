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

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.Holder> {
    protected final List<Product> items;
    private final int layout;
    private final Consumer<Product> favorite;

    public ProductAdapter(List<Product> items, int layout, Consumer<Product> favorite) {
        this.items = items;
        this.layout = layout;
        this.favorite = favorite;
    }

    public static class Holder extends RecyclerView.ViewHolder {
        Holder(View row) { super(row); }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Product p = items.get(position);
        View row = holder.itemView;
        row.setOnClickListener(v -> Catalog.open(v.getContext(), p));
        if (layout == R.layout.item_wishlist_product) {
            bind(row, p, R.id.tv_name, R.id.tv_price, R.id.iv_product);
            TextView quantity = row.findViewById(R.id.tv_quantity);
            p.quantity = Math.min(Math.max(1, p.quantity), p.stockQuantity);
            quantity.setText(String.valueOf(p.quantity));
            row.findViewById(R.id.tv_plus).setOnClickListener(v -> {
                if (p.quantity < p.stockQuantity) quantity.setText(String.valueOf(++p.quantity));
            });
            row.findViewById(R.id.tv_minus).setOnClickListener(v -> {
                if (p.quantity > 1) quantity.setText(String.valueOf(--p.quantity));
                else favorite.accept(p);
            });
            row.setOnLongClickListener(v -> {
                favorite.accept(p);
                return true;
            });
        } else {
            bind(row, p, R.id.tvName, R.id.tvPrice, R.id.ivProduct);
            actions(row, p, R.id.ivFavorite, R.id.ivAdd);
        }
    }

    protected void bind(View row, Product p, int name, int price, int image) {
        ((TextView) row.findViewById(name)).setText(p.getName());
        ((TextView) row.findViewById(price)).setText(MoneyUtil.vnd(p.getPrice()));
        Catalog.photo(row.findViewById(image), p);
    }

    protected void actions(View row, Product p, int heart, int plus) {
        ImageView icon = row.findViewById(heart);
        Catalog.heart(icon, p);
        icon.setOnClickListener(v -> favorite.accept(p));
        row.findViewById(plus).setOnClickListener(v -> com.example.nt118r12.CartOptions.quick(v,p));
    }

    @Override
    public int getItemCount() { return items.size(); }
}
