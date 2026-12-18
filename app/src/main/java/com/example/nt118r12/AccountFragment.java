package com.example.nt118r12;

import android.content.Intent;
import android.widget.TextView;
import android.widget.ImageView;
import com.bumptech.glide.Glide;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import com.example.nt118r12.network.Requests;
import com.example.nt118r12.seller.SellerHomepageActivity;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

public class AccountFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_account, container, false);

        final int rootPadTop = view.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(v.getPaddingLeft(), rootPadTop + bars.top,
                    v.getPaddingRight(), v.getPaddingBottom());
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(view);

        view.findViewById(R.id.menu_orders).setOnClickListener(v ->
                startActivity(new Intent(getActivity(), CustomerOrdersActivity.class)));
        view.findViewById(R.id.menu_address).setOnClickListener(v ->
                startActivity(new Intent(getActivity(), DeliveryAddressActivity.class)));

        return view;
    }

    private Api.User user;
    private NotificationCenter inbox;

    @Override
    public void onResume() {
        super.onResume();
        if (inbox!=null) inbox.refresh();
    }

    @Override
    public void onDestroyView() {
        inbox = null;
        super.onDestroyView();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        user = null;
        inbox = new NotificationCenter(view.findViewById(R.id.menu_settings),getViewLifecycleOwner(),false);
        TextView name = view.findViewById(R.id.tv_name);
        name.setText("Đang tải…");
        AppCompatButton logout = view.findViewById(R.id.btn_logout);
        logout.setElevation(0);
        Network net = Network.get(requireContext());
        logout.setOnClickListener(v -> Requests.send(getViewLifecycleOwner(), view, logout, net.api.logout(), result -> {
            net.session.clear();
            startActivity(new Intent(requireContext(), LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        }, logout::performClick));
        view.findViewById(R.id.btn_edit_profile).setOnClickListener(v -> {
            if (user == null) load(view);
            else edit(view);
        });
        view.findViewById(R.id.menu_my_shop).setOnClickListener(v -> {
            if (user == null) load(view);
            else if (user.shopName == null || user.shopName.trim().isEmpty()) openShop(view);
            else seller();
        });
        view.post(() -> {
            if (getView() == view) load(view);
        });
    }

    private void load(View view) {
        TextView name = view.findViewById(R.id.tv_name);
        Requests.send(getViewLifecycleOwner(), view, name, Network.get(requireContext()).api.me(),
                result -> render(view, result), () -> load(view), () -> name.setText("Không tải được hồ sơ"));
    }

    private void render(View view, Api.User result) {
        user = result;
        TextView name = view.findViewById(R.id.tv_name);
        name.setText(result.fullName);
        ImageView avatar = view.findViewById(R.id.iv_avatar);
        Glide.with(this).load(result.avatarUrl).centerCrop().into(avatar);
    }

    private void edit(View view) {
        AccountDialog form = new AccountDialog(requireContext(), getViewLifecycleOwner(), "Sửa thông tin");
        form.field("fullName", "Họ tên", user.fullName);
        form.field("email", "Email", user.email);
        form.field("phone", "Số điện thoại", user.phone);
        form.field("avatarUrl", "Đường dẫn ảnh đại diện (HTTPS)", user.avatarUrl);
        form.submit("Lưu", Network.get(requireContext()).api::update, result -> render(view, result));
        form.show();
    }

    private void openShop(View view) {
        AccountDialog form = new AccountDialog(requireContext(), getViewLifecycleOwner(), "Mở cửa hàng");
        form.field("shopName", "Tên cửa hàng", null);
        form.field("shopDescription", "Mô tả cửa hàng", null);
        form.field("shopLogoUrl", "Đường dẫn biểu trưng (HTTPS)", null);
        form.submit("Mở cửa hàng", Network.get(requireContext()).api::openShop, result -> {
            render(view, result);
            seller();
        });
        form.show();
    }

    private void seller() {
        startActivity(new Intent(requireContext(), SellerHomepageActivity.class));
    }
}