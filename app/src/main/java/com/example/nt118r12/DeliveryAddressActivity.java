package com.example.nt118r12;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import com.example.nt118r12.network.Requests;
import java.util.List;

public class DeliveryAddressActivity extends AppCompatActivity {
    private LinearLayout list;
    private AppCompatButton use;
    private View add;
    private Api api;
    private long selected;
    private CharSequence original;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_delivery_address);
        CustomerOrdersActivity.applySystemBarInsets(findViewById(R.id.root));
        api = Network.get(this).api;
        findViewById(R.id.ivBack).setOnClickListener(v -> finish());
        use = findViewById(R.id.btnUseAddress);
        original = use.getText();
        add = findViewById(R.id.btnAddAddress);
        list = (LinearLayout) add.getParent();
        list.setSaveFromParentEnabled(false);
        list.removeViews(0, 2);
        add.setEnabled(false);
        add.setOnClickListener(v -> edit(null));
        use.setOnClickListener(v -> choose());
        use.setText("Đang tải địa chỉ…");
        use.post(this::load);
    }

    private void load() {
        if (isFinishing() || isDestroyed()) return;
        add.setEnabled(false);
        Requests.send(this, use, use, api.addresses(), this::render, this::load, () -> {
            use.setText("Thử tải lại địa chỉ");
            use.setOnClickListener(v -> load());
        });
    }

    private void render(List<Api.Address> addresses) {
        list.removeViews(0, list.indexOfChild(add));
        add.setEnabled(true);
        selected = 0;
        for (Api.Address address : addresses) {
            if (address.isDefault == 1) selected = address.id;
            addRow(address);
        }
        if (addresses.isEmpty()) {
            use.setText("Chưa có địa chỉ · Thêm mới");
            use.setOnClickListener(v -> edit(null));
        } else {
            if (selected == 0) selected = addresses.get(0).id;
            use.setText(original);
            use.setOnClickListener(v -> choose());
            highlight();
        }
    }

    private void addRow(Api.Address address) {
        View template = getLayoutInflater().inflate(R.layout.activity_delivery_address, null, false);
        LinearLayout card = template.findViewById(list.getChildCount() == 1 ? R.id.cardHome : R.id.cardOffice);
        ((ViewGroup) card.getParent()).removeView(card);
        LinearLayout info = (LinearLayout) card.getChildAt(1);
        View heading = info.getChildAt(0);
        TextView title = (TextView) (heading instanceof ViewGroup ? ((ViewGroup) heading).getChildAt(0) : heading);
        title.setText(address.isDefault == 1 ? "Địa chỉ mặc định" : "Địa chỉ giao hàng");
        ((TextView) info.getChildAt(1)).setText(address.recipientName + " · " + address.recipientPhone);
        ((TextView) info.getChildAt(2)).setText(address.addressText);
        card.setTag(address.id);
        card.setOnClickListener(v -> {
            if (!add.isEnabled()) return;
            selected = address.id;
            highlight();
        });
        card.getChildAt(2).setOnClickListener(v -> {
            if (add.isEnabled()) edit(address);
        });
        list.addView(card, list.indexOfChild(add));
    }

    private void highlight() {
        for (int i = 0; i < list.indexOfChild(add); i++) {
            LinearLayout card = (LinearLayout) list.getChildAt(i);
            boolean checked = Long.valueOf(selected).equals(card.getTag());
            ((RadioButton) card.getChildAt(0)).setChecked(checked);
            card.setBackgroundResource(checked ? R.drawable.bg_card_selected : R.drawable.bg_card);
        }
    }

    private void choose() {
        if (selected == 0) return;
        add.setEnabled(false);
        Requests.send(this, use, use, api.select(selected), result -> {
            setResult(RESULT_OK, new Intent().putExtra("addressId", result.id));
            finish();
        }, this::choose, () -> add.setEnabled(true));
    }

    private void edit(Api.Address address) {
        boolean create = address == null;
        AccountDialog form = new AccountDialog(this, this, create ? "Thêm địa chỉ" : "Sửa địa chỉ");
        form.field("recipientName", "Tên người nhận", create ? null : address.recipientName);
        form.field("recipientPhone", "Số điện thoại", create ? null : address.recipientPhone);
        form.field("addressText", "Địa chỉ giao hàng", create ? null : address.addressText);
        if (!create && address.inUse == 1) {
            form.note("Địa chỉ đã có đơn hàng. Khi đổi thông tin, địa chỉ mới sẽ được đặt làm mặc định và đơn cũ vẫn giữ địa chỉ cũ.");
        }
        form.submit("Lưu", data -> create ? api.add(data) : api.edit(address.id, data), result -> load());
        if (!create && address.inUse == 0) {
            form.action("Xóa địa chỉ", false, () -> {
                form.dismiss();
                AccountDialog confirm = new AccountDialog(this, this, "Xóa địa chỉ này?");
                confirm.note(address.addressText);
                confirm.submit("Xóa", data -> api.delete(address.id), result -> load());
                confirm.show();
            });
        }
        form.show();
    }
}
