package com.example.nt118r12;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewTreeLifecycleOwner;
import com.example.nt118r12.models.CartItem;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import com.example.nt118r12.network.Requests;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CartOptions {
    private final LifecycleOwner owner;
    private final View root;
    private final List<Product> products;
    private final List<CartItem.Selection> choices = new ArrayList<>();
    private final Api api;
    private int selected, quantity;

    private CartOptions(LifecycleOwner owner, View root, List<Product> products) {
        this.owner = owner;
        this.root = root;
        this.products = products;
        api = Network.get(root.getContext()).api;
    }

    public static void quick(View anchor, Product product) {
        LifecycleOwner owner = ViewTreeLifecycleOwner.get(anchor);
        if (owner != null) new CartOptions(owner,anchor,Collections.singletonList(product)).choose();
    }

    static void wishlist(Fragment fragment,List<Product> loaded,Map<String,String> filters) {
        View root = fragment.requireView();
        CartOptions options = new CartOptions(fragment.getViewLifecycleOwner(),root,new ArrayList<>());
        Map<String,String> params = new HashMap<>(filters);
        params.put("limit","50");
        options.collect(params,loaded,1);
    }

    private void collect(Map<String,String> params,List<Product> loaded,int page) {
        params.put("page",String.valueOf(page));
        Catalog.request(owner,root,api.products(params),data -> {
            for (Product p : data.items) {
                for (Product old : loaded) if (old.id == p.id) p.quantity = old.quantity;
                products.add(p);
            }
            if (products.size() < data.total && !data.items.isEmpty()) collect(params,loaded,page+1);
            else if (!products.isEmpty()) choose();
        }, () -> {}, () -> collect(params,loaded,page));
    }

    private void choose() {
        if (!owner.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) return;
        Product p = products.get(choices.size());
        if (p.stockQuantity <= 0) {
            Toast.makeText(root.getContext(),p.getName()+" đã hết hàng. Chưa thêm sản phẩm nào.",Toast.LENGTH_LONG).show();
            return;
        }
        BottomSheetDialog dialog = new BottomSheetDialog(root.getContext());
        View view = LayoutInflater.from(root.getContext()).inflate(R.layout.bottom_sheet_product_options,null);
        dialog.setContentView(view);
        LifecycleEventObserver observer = (source,event) -> {
            if (event == Lifecycle.Event.ON_DESTROY) dialog.dismiss();
        };
        owner.getLifecycle().addObserver(observer);
        dialog.setOnDismissListener(d -> owner.getLifecycle().removeObserver(observer));
        Catalog.photo(view.findViewById(R.id.ivProductOption),p);
        ((TextView)view.findViewById(R.id.tvOptionPrice)).setText(p.getName()+" · "+MoneyUtil.vnd(p.getPrice()));
        ((TextView)view.findViewById(R.id.tvOptionStock)).setText("Còn "+p.stockQuantity+" sản phẩm");
        String[] sizes = p.sizes.split(",");
        ViewGroup grid = view.findViewById(R.id.glSizeSelection);
        for (int i=0;i<grid.getChildCount();i++) {
            TextView chip = (TextView)grid.getChildAt(i);
            if (i>=sizes.length) {
                chip.setVisibility(View.GONE);
                continue;
            }
            int index = i;
            chip.setText(sizes[i]);
            chip.setOnClickListener(v -> {
                selected = index;
                for (int n=0;n<grid.getChildCount();n++) {
                    TextView c = (TextView)grid.getChildAt(n);
                    c.setBackgroundResource(n==index ? R.drawable.bg_chip_selected : R.drawable.bg_chip_unselected);
                    c.setTextColor(ContextCompat.getColor(c.getContext(),n==index ? R.color.white : R.color.text_primary));
                }
            });
        }
        grid.getChildAt(0).performClick();
        TextView value = view.findViewById(R.id.tvQuantity);
        quantity = Math.max(1,Math.min(p.quantity,p.stockQuantity));
        value.setText(String.valueOf(quantity));
        view.findViewById(R.id.btnDecreaseQty).setOnClickListener(v -> {
            if (quantity>1) value.setText(String.valueOf(--quantity));
        });
        view.findViewById(R.id.btnIncreaseQty).setOnClickListener(v -> {
            if (quantity<p.stockQuantity) value.setText(String.valueOf(++quantity));
        });
        TextView confirm = view.findViewById(R.id.btnConfirm);
        confirm.setBackgroundResource(R.drawable.bg_btn_primary);
        confirm.setText(choices.size()+1 < products.size() ? "Tiếp theo" : "Thêm vào giỏ hàng");
        confirm.setOnClickListener(v -> {
            CartItem.Selection choice = new CartItem.Selection(p.id,sizes[selected],quantity);
            if (choices.size()+1 < products.size()) {
                choices.add(choice);
                dialog.dismiss();
                choose();
                return;
            }
            List<CartItem.Selection> batch = new ArrayList<>(choices);
            batch.add(choice);
            dialog.setCancelable(false);
            Requests.send(owner,view,confirm,api.addBatch(Collections.singletonMap("items",batch)), rows -> {
                dialog.dismiss();
                Toast.makeText(root.getContext(),"Đã thêm vào giỏ hàng",Toast.LENGTH_SHORT).show();
            },confirm::performClick,() -> dialog.setCancelable(true));
        });
        dialog.show();
    }
}
