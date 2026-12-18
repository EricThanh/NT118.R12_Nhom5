package com.example.nt118r12;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

public class ProductDetailActivity extends AppCompatActivity {
    public static final String PRODUCT_EXTRA = "PRODUCT_EXTRA";
    private Api api;
    private Product product;
    private String selectedSize;
    private int quantity = 1;
    private ImageView favorite;
    private TextView cart;

    private TextView label(int id) { return findViewById(id); }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_product_detail);
        api = Network.get(this).api;
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        favorite = findViewById(R.id.btn_favorite);
        favorite.setEnabled(false);
        cart = label(R.id.btn_add_to_cart);
        cart.setStateListAnimator(null);
        cart.setElevation(0);
        cart.setEnabled(false);
        cart.setText("Đang tải…");
        for (int id : new int[]{R.id.tv_product_price,R.id.tv_rating,R.id.tv_reviews_count,R.id.tv_sold_count,
                R.id.tv_description,R.id.tv_reviews_header,R.id.tv_slider_indicator}) label(id).setText("");
        findViewById(R.id.tv_selected_color).setVisibility(View.GONE);
        findViewById(R.id.rv_color_swatches).setVisibility(View.GONE);
        if (state != null) {
            selectedSize = state.getString("size");
            quantity = state.getInt("quantity",1);
        }
        label(R.id.tv_product_name).setText("Đang tải sản phẩm…");
        findViewById(android.R.id.content).post(this::load);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        state.putString("size",selectedSize);
        state.putInt("quantity",quantity);
        super.onSaveInstanceState(state);
    }

    private void load() {
        if (isFinishing() || isDestroyed()) return;
        long id = getIntent().getLongExtra(PRODUCT_EXTRA,0);
        Catalog.request(this, favorite, api.product(id), this::showProduct, () -> {
            label(R.id.tv_product_name).setText("Không tải được sản phẩm");
            cart.setText("Thử lại");
            cart.setEnabled(true);
            cart.setOnClickListener(v -> {
                cart.setEnabled(false);
                cart.setText("Đang tải…");
                load();
            });
        }, this::load);
    }

    private void showProduct(Product p) {
        product = p;
        label(R.id.tv_product_name).setText(p.getName());
        label(R.id.tv_product_price).setText(MoneyUtil.vnd(p.getPrice()));
        label(R.id.tv_rating).setText(p.rating == null ? "—" : String.format(new Locale("vi","VN"),"%.1f",p.rating));
        label(R.id.tv_reviews_count).setText("(" + p.reviewCount + " đánh giá)");
        label(R.id.tv_reviews_header).setText("Đánh giá (" + p.reviewCount + ")");
        label(R.id.tv_sold_count).setText("Đã bán " + p.sold);
        label(R.id.tv_slider_indicator).setText("1/1");
        label(R.id.tv_description).setText(p.shopName + " · " + p.categoryName + " · Còn " + p.stockQuantity
                + (p.description == null ? "" : "\n" + p.description));
        label(R.id.tv_read_more).setOnClickListener(v -> shop());
        label(R.id.tv_description).setOnClickListener(v -> shop());
        label(R.id.tv_see_all_reviews).setOnClickListener(v -> reviews());
        label(R.id.tv_reviews_count).setOnClickListener(v -> reviews());
        label(R.id.tv_size_guide).setOnClickListener(v -> {
            AccountDialog guide = new AccountDialog(this,this,"Cỡ có sẵn");
            guide.note(p.categoryName + " · " + p.sizes.replace(",",", "));
            guide.show();
        });
        Catalog.heart(favorite,p);
        favorite.setOnClickListener(v -> Catalog.favorite(this,favorite,p,() -> Catalog.heart(favorite,p)));
        ViewPager2 slider = findViewById(R.id.vp_product_slider);
        slider.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @NonNull
            public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
                ImageView image = new ImageView(parent.getContext());
                image.setLayoutParams(new ViewGroup.LayoutParams(-1,-1));
                image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                image.setPadding(32,32,32,32);
                return new RecyclerView.ViewHolder(image) {};
            }
            public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
                Catalog.photo((ImageView)holder.itemView,p);
            }
            public int getItemCount() { return 1; }
        });
        sizes();
        quantity = Math.min(quantity,p.stockQuantity);
        findViewById(R.id.btn_decrease_qty).setOnClickListener(v -> {
            if (quantity > 1) quantity--;
            price();
        });
        findViewById(R.id.btn_increase_qty).setOnClickListener(v -> {
            if (quantity < p.stockQuantity) quantity++;
            price();
        });
        cart.setEnabled(p.stockQuantity > 0 && !p.shop.own);
        cart.setOnClickListener(v -> {
            if (quantity == 0) return;
            com.example.nt118r12.models.CartItem.Selection choice =
                    new com.example.nt118r12.models.CartItem.Selection(p.id,selectedSize,quantity);
            com.example.nt118r12.network.Requests.send(this,cart,cart,api.addCart(choice), rows ->
                    android.widget.Toast.makeText(this,"Đã thêm vào giỏ hàng",android.widget.Toast.LENGTH_SHORT).show(),
                    cart::performClick);
        });
        price();
    }

    private void price() {
        label(R.id.tv_quantity).setText(String.valueOf(quantity));
        cart.setText(product.shop.own ? "Sản phẩm của bạn" : quantity == 0 ? "Hết hàng" : "Thêm vào giỏ - " + MoneyUtil.vnd(product.getPrice() * quantity));
    }

    private void sizes() {
        String[] sizes = product.sizes.split(",");
        if (!java.util.Arrays.asList(sizes).contains(selectedSize)) selectedSize = sizes[0];
        RecyclerView row = findViewById(R.id.rv_sizes);
        row.setLayoutManager(new LinearLayoutManager(this,LinearLayoutManager.HORIZONTAL,false));
        row.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @NonNull
            public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
                View chip = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_size_chip,parent,false);
                return new RecyclerView.ViewHolder(chip) {};
            }
            public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
                TextView chip = (TextView)holder.itemView;
                String value = sizes[position];
                chip.setText(value);
                boolean active = value.equals(selectedSize);
                chip.setBackgroundResource(active ? R.drawable.seller_bg_ink_r8 : R.drawable.seller_bg_btn_outlined);
                chip.setTextColor(ContextCompat.getColor(chip.getContext(),active ? R.color.white : R.color.seller_ink));
                chip.setOnClickListener(v -> {
                    selectedSize = value;
                    notifyDataSetChanged();
                });
            }
            public int getItemCount() { return sizes.length; }
        });
    }

    private void shop() {
        Product.Shop shop = product.shop;
        AccountDialog dialog = new AccountDialog(this,this,shop.shopName);
        if (shop.shopDescription != null) dialog.note(shop.shopDescription);
        if (product.description != null) dialog.note(product.description);
        if (!shop.own) {
            dialog.submit(shop.following ? "Bỏ theo dõi" : "Theo dõi cửa hàng",
                    data -> shop.following ? api.unfollow(product.sellerId) : api.follow(product.sellerId),
                    result -> {
                        shop.following = result.following;
                        android.widget.Toast.makeText(this,shop.following ? "Đã theo dõi cửa hàng" : "Đã bỏ theo dõi",
                                android.widget.Toast.LENGTH_SHORT).show();
                    });
        }
        dialog.note(product.similar.isEmpty() ? "Chưa có sản phẩm tương tự" : "Sản phẩm tương tự");
        for (Product other : product.similar) {
            dialog.action(other.getName() + " · " + MoneyUtil.vnd(other.getPrice()),false,() -> {
                dialog.dismiss();
                Catalog.open(this,other);
            });
        }
        dialog.show();
    }

    private void reviews() {
        AccountDialog dialog = new AccountDialog(this,this,"Đánh giá (" + product.reviewCount + ")");
        if (product.reviews.isEmpty()) dialog.note("Chưa có đánh giá.");
        for (Product.Review review : product.reviews) {
            dialog.note(review.fullName + " · " + review.reviewRating + "/5 · Cỡ " + review.size
                    + "\n" + time(review.reviewedAt) + (review.reviewText == null ? "" : "\n" + review.reviewText));
        }
        dialog.show();
    }

    private String time(String utc) {
        SimpleDateFormat input = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",Locale.ROOT);
        input.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            return new SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.ROOT).format(input.parse(utc));
        } catch (java.text.ParseException error) {
            return "";
        }
    }
}
