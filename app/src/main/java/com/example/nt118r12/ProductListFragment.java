package com.example.nt118r12;

import android.os.Bundle;
import android.view.View;
import android.widget.PopupMenu;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;

public class ProductListFragment extends CatalogFragment {
    static final String[] SORTS = {"newest","popular","best","priceAsc","priceDesc"};
    static final String[] LABELS = {"Mới nhất","Phổ biến","Bán chạy","Giá tăng","Giá giảm"};

    public ProductListFragment() { super(R.layout.fragment_product_list); }

    @Override
    public void onViewCreated(@NonNull View root, Bundle state) {
        setup(root,R.id.rv_products_grid,R.id.tv_items_found,R.layout.item_product_grid,
                new GridLayoutManager(requireContext(),2));
        watch(root.findViewById(R.id.et_search_products));
        root.findViewById(R.id.btn_filter).setOnClickListener(v ->
                FilterSortBottomSheet.show(this, query, filters -> {
                    query.clear();
                    query.putAll(filters);
                    sortLabel(root);
                    reload();
                }));
        sortLabel(root);
        root.findViewById(R.id.layout_sort).setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(requireContext(), v);
            for (int i = 0; i < SORTS.length; i++) menu.getMenu().add(0,i,0,LABELS[i]);
            menu.getMenu().add(0,SORTS.length,0,"Đã xem gần đây");
            menu.setOnMenuItemClickListener(item -> {
                int index = item.getItemId();
                if (index == SORTS.length) {
                    query.put("scope","history");
                    query.remove("sort");
                } else {
                    query.remove("scope");
                    query.put("sort",SORTS[index]);
                }
                sortLabel(root);
                reload();
                return true;
            });
            menu.show();
        });
    }

    private void sortLabel(View root) {
        TextView label = root.findViewById(R.id.tv_sort_by);
        int i = java.util.Arrays.asList(SORTS).indexOf(query.get("sort"));
        label.setText("history".equals(query.get("scope")) ? "Đã xem gần đây" : "Sắp xếp: " + LABELS[Math.max(0,i)]);
    }

    @Override
    void loaded(int count) {
        showStatus(count == 0 ? "Không có sản phẩm" : count + " sản phẩm");
    }
}
