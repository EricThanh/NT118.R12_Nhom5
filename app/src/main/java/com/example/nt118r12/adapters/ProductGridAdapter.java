package com.example.nt118r12.adapters;

import android.view.View;
import android.widget.TextView;
import androidx.annotation.NonNull;
import com.example.nt118r12.Catalog;
import com.example.nt118r12.R;
import com.example.nt118r12.models.Product;
import java.util.List;
import java.util.function.Consumer;

public class ProductGridAdapter extends ProductAdapter {
    public ProductGridAdapter(List<Product> items, Consumer<Product> favorite) {
        super(items, R.layout.item_product_grid, favorite);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Product p = items.get(position);
        View row = holder.itemView;
        bind(row, p, R.id.tv_product_name, R.id.tv_product_price, R.id.iv_product_thumb);
        actions(row, p, R.id.iv_favorite, R.id.btn_quick_add);
        TextView info = row.findViewById(R.id.tv_product_colors);
        info.setText(p.stockQuantity == 0 ? "Hết hàng" : p.categoryName);
        row.setOnClickListener(v -> Catalog.open(v.getContext(), p));
    }
}
