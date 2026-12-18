package com.example.nt118r12.seller;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.content.ContextCompat;
import com.example.nt118r12.AccountDialog;
import com.example.nt118r12.Catalog;
import com.example.nt118r12.R;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import retrofit2.Call;

public class AddProductActivity extends SellerScreen {
    private EditText name,category,price,stock;
    private TextView draft,publish,title;
    private final Set<String> sizes = new LinkedHashSet<>();
    private final List<LinearLayout> rows = new ArrayList<>();
    private List<Api.Category> categories;
    private long id;
    private int expectedStock;
    private String image="",description="";
    private boolean ready,saving;
    private Bundle restored;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup(R.layout.activity_add_product,0);
        id = getIntent().getLongExtra("id",0);
        restored = state;
        View back = findViewById(R.id.btn_back);
        title = text((View)back.getParent(),1);
        back.setOnClickListener(v -> {if (!saving) finish();});
        name = findViewById(R.id.et_product_name);
        category = findViewById(R.id.et_category);
        price = findViewById(R.id.et_price);
        stock = findViewById(R.id.et_stock);
        draft = findViewById(R.id.btn_save_draft);
        publish = findViewById(R.id.btn_publish);
        category.setFocusable(false);
        category.setHint("Chọn danh mục");
        category.setOnClickListener(v -> pickCategory());
        findViewById(R.id.btn_add_photo).setOnClickListener(v -> metadata());
        LinearLayout first = (LinearLayout)findViewById(R.id.size_38).getParent();
        rows.add(first);
        first.setVisibility(View.GONE);
        LinearLayout panel = (LinearLayout)first.getParent();
        text(panel,0).setText("Ảnh và mô tả sản phẩm");
        for (int n=1;n<3;n++) {
            LinearLayout row = new LinearLayout(this);
            row.setVisibility(View.GONE);
            panel.addView(row,panel.indexOfChild(first)+n,new LinearLayout.LayoutParams(first.getLayoutParams()));
            rows.add(row);
            for (int i=0;i<4;i++) {
                TextView template = text(first,i);
                TextView chip = new TextView(this);
                chip.setGravity(template.getGravity());
                chip.setIncludeFontPadding(false);
                chip.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,template.getTextSize());
                chip.setTypeface(template.getTypeface());
                row.addView(chip,new LinearLayout.LayoutParams((LinearLayout.LayoutParams)template.getLayoutParams()));
            }
        }
        draft.setOnClickListener(v -> save(false));
        publish.setOnClickListener(v -> save(true));
        enable(false);
    }

    void load() {
        if (ready || saving) return;
        fetch(api.categories(),title,data -> {
            categories = data;
            if (restored!=null && restored.getBoolean("ready")) {
                sizes.addAll(restored.getStringArrayList("sizes"));
                expectedStock = restored.getInt("expected");
                image = restored.getString("image","");
                description = restored.getString("description","");
                finishLoading();
            } else if (id==0) finishLoading();
            else fetch(api.sellerProduct(id),title,this::edit);
        });
    }

    private void edit(Product p) {
        name.setText(p.getName());
        price.setText(String.valueOf((long)p.getPrice()));
        stock.setText(String.valueOf(p.stockQuantity));
        category.setText(p.categoryName);
        sizes.addAll(Arrays.asList(p.sizes.split(",")));
        image = p.imageUrl==null ? "" : p.imageUrl;
        description = p.description==null ? "" : p.description;
        expectedStock = p.stockQuantity;
        finishLoading();
    }

    private void finishLoading() {
        ready = true;
        title.setText(id==0 ? "Thêm sản phẩm" : "Sửa sản phẩm");
        for (Api.Category c : categories) if (c.categoryName.equals(category.getText().toString())) bindSizes(c);
        text(findViewById(R.id.btn_add_photo),1).setText(image.isEmpty() ? "Thêm" : "Sửa");
        enable(true);
    }

    private void enable(boolean enabled) {
        for (View v : new View[]{name,category,price,stock,draft,publish,findViewById(R.id.btn_add_photo)}) v.setEnabled(enabled);
        for (LinearLayout row : rows) for (int i=0;i<4;i++) row.getChildAt(i).setEnabled(enabled);
    }

    private void metadata() {
        AccountDialog form = dialog("Ảnh và mô tả");
        form.field("image","Đường dẫn ảnh HTTPS",image);
        form.field("description","Mô tả sản phẩm",description);
        form.action("Áp dụng",true,() -> {
            image = form.value("image");
            description = form.value("description");
            text(findViewById(R.id.btn_add_photo),1).setText(image.isEmpty() ? "Thêm" : "Sửa");
            form.dismiss();
        });
        form.show();
    }

    private void pickCategory() {
        PopupMenu menu = new PopupMenu(this,category);
        for (int i=0;i<categories.size();i++) menu.getMenu().add(0,i,0,categories.get(i).categoryName);
        menu.setOnMenuItemClickListener(item -> {
            Api.Category c = categories.get(item.getItemId());
            category.setText(c.categoryName);
            category.setError(null);
            sizes.retainAll(c.sizes);
            if (c.sizes.size()==1) sizes.add(c.sizes.get(0));
            bindSizes(c);
            return true;
        });
        menu.show();
    }

    private void bindSizes(Api.Category c) {
        for (int i=0;i<12;i++) {
            LinearLayout row = rows.get(i/4);
            if (i%4==0) row.setVisibility(i<c.sizes.size() ? View.VISIBLE : View.GONE);
            TextView chip = text(row,i%4);
            chip.setVisibility(i<c.sizes.size() ? View.VISIBLE : View.INVISIBLE);
            if (i>=c.sizes.size()) continue;
            String value = c.sizes.get(i);
            chip.setText(value);
            style(chip,sizes.contains(value));
            chip.setOnClickListener(v -> {
                if (!sizes.add(value) && c.sizes.size()>1) sizes.remove(value);
                style(chip,sizes.contains(value));
            });
        }
    }

    private void style(TextView chip,boolean selected) {
        chip.setSelected(selected);
        chip.setBackgroundResource(selected ? R.drawable.seller_bg_size_chip_selected : R.drawable.seller_bg_size_chip);
        chip.setTextColor(ContextCompat.getColor(this,selected ? R.color.white : R.color.seller_ink_filter));
    }

    private void save(boolean active) {
        if (saving || !ready) return;
        if (name.getText().toString().trim().isEmpty()) {name.setError("Nhập tên sản phẩm."); return;}
        if (sizes.isEmpty()) {category.setError("Chọn danh mục và ít nhất một cỡ."); return;}
        Map<String,Object> body = new HashMap<>();
        try {
            body.put("price",Long.parseLong(price.getText().toString()));
            body.put("stockQuantity",Integer.parseInt(stock.getText().toString()));
        } catch (NumberFormatException e) {
            Toast.makeText(this,"Nhập giá và tồn kho bằng số nguyên hợp lệ.",Toast.LENGTH_SHORT).show();
            return;
        }
        body.put("categoryName",category.getText().toString());
        body.put("name",name.getText().toString().trim());
        body.put("isActive",active);
        body.put("sizes",new ArrayList<>(sizes));
        body.put("imageUrl",image);
        body.put("description",description);
        if (id!=0) body.put("expectedStock",expectedStock);
        Call<Product> call = id==0 ? api.createProduct(body) : api.editProduct(id,body);
        saving = true;
        enable(false);
        title.setText("Đang lưu…");
        Catalog.request(this,root,call,p -> {
            Toast.makeText(this,active ? "Đã đăng bán" : "Đã lưu trong mục Đã ẩn",Toast.LENGTH_SHORT).show();
            finish();
        },() -> {saving=false;finishLoading();},() -> save(active));
    }

    protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("ready",ready);
        state.putInt("expected",expectedStock);
        state.putStringArrayList("sizes",new ArrayList<>(sizes));
        state.putString("image",image);
        state.putString("description",description);
        super.onSaveInstanceState(state);
    }
}
