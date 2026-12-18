package com.example.nt118r12;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.adapters.CartAdapter;
import com.example.nt118r12.models.CartItem;
import com.example.nt118r12.models.Order;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import retrofit2.Call;

public class CartFragment extends Fragment implements CartAdapter.Listener {
    private final Set<Long> excluded = new HashSet<>();
    private final List<CartItem> all = new ArrayList<>(), visible = new ArrayList<>();
    private CartAdapter adapter;
    private EditText search, code;
    private TextView title, amount, apply, checkout;
    private Api api;
    private boolean busy;
    private String[] vouchers = {};
    private Long reduced;

    public CartFragment() { super(R.layout.fragment_cart); }

    @Override
    public void onViewCreated(@NonNull View root, Bundle state) {
        int top = root.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(root,(v,insets) -> {
            int bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()).top;
            v.setPadding(v.getPaddingLeft(),top+bars,v.getPaddingRight(),v.getPaddingBottom());
            return insets;
        });
        api = Network.get(requireContext()).api;
        title = root.findViewById(R.id.tv_title);
        amount = root.findViewById(R.id.tv_total_amount);
        search = root.findViewById(R.id.et_search);
        code = root.findViewById(R.id.et_voucher);
        apply = root.findViewById(R.id.btn_apply_voucher);
        checkout = root.findViewById(R.id.btn_checkout);
        RecyclerView list = root.findViewById(R.id.rv_cart);
        adapter = new CartAdapter(visible,excluded,this);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        watch(search,this::render);
        watch(code,() -> {resetDiscount(); render();});
        apply.setOnClickListener(v -> applyCode());
        code.setOnLongClickListener(v -> {saved(); return true;});
        checkout.setOnClickListener(v -> {
            if (reduced == null && !code.getText().toString().trim().isEmpty()) {
                applyCode();
                return;
            }
            startActivity(new Intent(requireContext(),CheckoutActivity.class)
                    .putExtra("ids",selection()).putExtra("codes",vouchers));
        });
        busy = false;
        all.clear();
        resetDiscount();
        render();
    }

    private void watch(EditText input,Runnable action) {
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable s) { action.run(); }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        View root = requireView();
        root.post(() -> {if (getView()==root && !busy) refresh();});
    }

    private void refresh() { update(api.cart(),this::refresh); }

    private void update(Call<List<CartItem>> call,Runnable retry) {
        if (busy) return;
        busy = true;
        render();
        Catalog.request(getViewLifecycleOwner(),requireView(),call,rows -> {
            busy = false;
            all.clear();
            all.addAll(rows);
            resetDiscount();
            if (rows.isEmpty()) code.setText("");
            render();
        },() -> {
            busy = false;
            render();
            if (all.isEmpty()) title.setText("Không tải được giỏ");
        }, retry);
    }

    private void resetDiscount() {
        reduced = null;
        vouchers = new String[0];
    }

    private String fold(String s) {
        return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replace('đ','d');
    }

    private long[] selection() {
        return all.stream().filter(i -> !excluded.contains(i.id)).mapToLong(i -> i.id).toArray();
    }

    private void render() {
        String q = fold(search.getText().toString().trim());
        long total = 0;
        visible.clear();
        for (CartItem i : all) {
            if (fold(i.name+" "+i.shopName).contains(q)) visible.add(i);
            if (!excluded.contains(i.id)) total += i.price*i.quantity;
        }
        adapter.notifyDataSetChanged();
        title.setText(busy ? "Đang tải…" : all.isEmpty() ? "Giỏ hàng trống" : visible.isEmpty() ? "Không tìm thấy" : "Giỏ hàng");
        amount.setText(MoneyUtil.vnd(reduced == null ? total : reduced));
        code.setEnabled(!busy);
        apply.setEnabled(!busy && total > 0 && !code.getText().toString().trim().isEmpty());
        apply.setBackgroundResource(apply.isEnabled() ? R.drawable.bg_btn_primary : R.drawable.bg_btn_disabled);
        apply.setText(reduced == null ? "Áp dụng" : "Đã áp dụng");
        checkout.setEnabled(!busy && total > 0);
    }

    public void select(CartItem item) {
        if (busy) return;
        if (!excluded.add(item.id)) excluded.remove(item.id);
        resetDiscount();
        render();
    }

    public void change(CartItem item,int quantity) {
        if (busy) return;
        if (quantity == 0) {
            AccountDialog dialog = new AccountDialog(requireContext(),getViewLifecycleOwner(),"Xóa khỏi giỏ hàng?");
            dialog.note(item.name+" · Cỡ "+item.size);
            dialog.submit("Xóa",data -> api.removeCart(item.id),rows -> refresh());
            dialog.show();
        } else {
            update(api.quantity(item.id,Collections.singletonMap("quantity",quantity)),() -> change(item,quantity));
        }
    }

    private void applyCode() {
        if (busy) return;
        Api.Purchase data = new Api.Purchase();
        data.cartItemIds = selection();
        data.voucherCodes = code.getText().toString().trim().split(",",-1);
        busy = true;
        resetDiscount();
        render();
        Catalog.request(getViewLifecycleOwner(),requireView(),api.preview(data),bill -> {
            busy = false;
            vouchers = data.voucherCodes;
            reduced = bill.totalAmount;
            render();
            long discount = bill.shops.stream().mapToLong(s -> s.discount).sum();
            Toast.makeText(requireContext(),"Đã lưu mã và giảm "+MoneyUtil.vnd(discount),Toast.LENGTH_SHORT).show();
        },() -> {busy=false;render();},this::applyCode);
    }

    private void saved() {
        Catalog.request(getViewLifecycleOwner(),requireView(),api.vouchers(),list -> {
            AccountDialog dialog = new AccountDialog(requireContext(),getViewLifecycleOwner(),"Mã đã lưu");
            if (list.isEmpty()) dialog.note("Bạn chưa lưu mã giảm giá nào.");
            for (Api.Voucher v : list) {
                dialog.note(v.shopName+" · Đơn từ "+MoneyUtil.vnd(v.minOrderAmount)+" · Hạn "+Order.time(v.expiresAt));
                dialog.action(v.code+" · Giảm "+MoneyUtil.vnd(v.discountAmount),false,() -> {
                    String current = code.getText().toString().trim();
                    code.setText(current.isEmpty() ? v.code : current+", "+v.code);
                    dialog.dismiss();
                });
            }
            dialog.show();
        },() -> {},this::saved);
    }
}
