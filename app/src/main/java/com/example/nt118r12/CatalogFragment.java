package com.example.nt118r12;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.adapters.ProductAdapter;
import com.example.nt118r12.adapters.ProductGridAdapter;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import retrofit2.Call;

abstract class CatalogFragment extends Fragment {
    final List<Product> items = new ArrayList<>();
    final Map<String,String> query = new HashMap<>();
    Api api;
    TextView status;
    RecyclerView list;
    private ProductAdapter adapter;
    private Call<Api.Page> pending;
    private int page, total, restorePage = 1;
    private android.os.Parcelable position;
    private final Runnable search = this::reload;

    CatalogFragment(int layout) { super(layout); }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        Bundle data = state == null ? getArguments() : state.getBundle("filters");
        if (data != null) for (String key : data.keySet()) query.put(key, data.getString(key));
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        Bundle filters = new Bundle();
        query.forEach(filters::putString);
        state.putBundle("filters", filters);
    }

    void setup(View root, int recycler, int info, int layout, LinearLayoutManager manager) {
        api = Network.get(requireContext()).api;
        list = root.findViewById(recycler);
        status = root.findViewById(info);
        list.setLayoutManager(manager);
        adapter = layout == R.layout.item_product_grid ? new ProductGridAdapter(items, this::toggle)
                : new ProductAdapter(items, layout, this::toggle);
        list.setAdapter(adapter);
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if ((dx > 0 || dy > 0) && pending == null && items.size() < total
                        && manager.findLastVisibleItemPosition() >= items.size() - 3) load(page + 1);
            }
        });
        showStatus("Đang tải…");
    }

    void watch(EditText field) {
        field.setText(query.get("q"));
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                query.put("q", s.toString().trim());
                cancel();
                total = 0;
                list.postDelayed(search, 350);
            }
        });
    }

    private void toggle(Product product) {
        View root = requireView();
        Catalog.favorite(getViewLifecycleOwner(), root, product, () -> {
            if (getView() != root) return;
            if ("favorites".equals(query.get("scope")) && !product.isFavorite()) reload();
            else {
                int index = items.indexOf(product);
                if (index >= 0) adapter.notifyItemChanged(index);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        View root = requireView();
        root.post(() -> {
            if (getView() == root) {
                if (!items.isEmpty()) {
                    restorePage = Math.max(1, page);
                    position = list.getLayoutManager().onSaveInstanceState();
                }
                cancel();
                load(1);
            }
        });
    }

    void reload() {
        position = null;
        restorePage = 1;
        cancel();
        load(1);
    }

    private void load(int next) {
        View root = requireView();
        Map<String,String> params = new HashMap<>(query);
        params.put("page", String.valueOf(next));
        params.put("limit", "12");
        if (next == 1) {
            page = 0;
            items.clear();
            adapter.notifyDataSetChanged();
            total = 0;
        }
        showStatus("Đang tải…");
        Call<Api.Page> current = api.products(params);
        pending = current;
        pending.enqueue(new com.example.nt118r12.network.ApiCallback<Api.Page>(root, () -> {
            if (getView() == root && pending == null && page + 1 == next) load(next);
        }) {
            @Override
            protected void success(Api.Page data) {
                pending = null;
                total = data.total;
                page = data.page;
                int start = items.size();
                items.addAll(data.items);
                adapter.notifyItemRangeInserted(start, data.items.size());
                if (page < restorePage && items.size() < total && !data.items.isEmpty()) {
                    load(page + 1);
                    return;
                }
                if (position != null) list.getLayoutManager().onRestoreInstanceState(position);
                position = null;
                restorePage = 1;
                loaded(total);
                list.post(() -> {
                    if (getView() == root && pending == null && items.size() < total && !data.items.isEmpty()
                            && !list.canScrollHorizontally(1) && !list.canScrollVertically(1)) load(page + 1);
                });
            }

            @Override
            protected void error(String message) {
                pending = null;
                showStatus("Không tải được sản phẩm");
                super.error(message);
            }
        });
    }

    abstract void loaded(int count);

    void showStatus(String message) {
        status.setText(message);
        status.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void cancel() {
        if (pending != null) pending.cancel();
        pending = null;
        list.removeCallbacks(search);
    }

    @Override
    public void onDestroyView() {
        cancel();
        list.setAdapter(null);
        list = null;
        status = null;
        items.clear();
        super.onDestroyView();
    }
}
