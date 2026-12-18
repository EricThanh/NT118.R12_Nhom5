package com.example.nt118r12;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

public class WishlistFragment extends CatalogFragment {
    public WishlistFragment() { super(R.layout.fragment_wishlist); }

    @Override
    public void onViewCreated(@NonNull View view, Bundle state) {
        query.put("scope","favorites");
        setup(view,R.id.rv_wishlist,R.id.tv_empty,R.layout.item_wishlist_product,new LinearLayoutManager(requireContext()));
        View header = view.findViewById(R.id.header_wishlist);
        int padding = header.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            int top = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()).top;
            header.setPadding(header.getPaddingLeft(),padding + top,header.getPaddingRight(),header.getPaddingBottom());
            return insets;
        });
        view.findViewById(R.id.btn_back).setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        watch(view.findViewById(R.id.et_search));
        view.findViewById(R.id.btn_add_all_to_cart).setOnClickListener(v -> {
            if (!items.isEmpty()) CartOptions.wishlist(this, new java.util.ArrayList<>(items), query);
        });
        view.findViewById(R.id.btn_clear_all).setOnClickListener(v -> {
            AccountDialog dialog = new AccountDialog(requireContext(),getViewLifecycleOwner(),"Xóa tất cả sản phẩm yêu thích?");
            dialog.note("Thao tác này áp dụng cả với các sản phẩm ngoài kết quả tìm kiếm.");
            dialog.submit("Xóa tất cả", data -> api.clearFavorites(), result -> reload());
            dialog.show();
        });
    }

    @Override
    void loaded(int count) {
        requireView().findViewById(R.id.btn_add_all_to_cart).setEnabled(count > 0);
        showStatus(count > 0 ? "" : query.getOrDefault("q","").isEmpty() ? "Chưa có sản phẩm yêu thích" : "Không tìm thấy sản phẩm");
    }
}
