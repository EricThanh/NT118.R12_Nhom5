package com.example.nt118r12.models;

public class CartItem {
    public long id, productId, sellerId, price;
    public int quantity, stockQuantity, isActive;
    public String name, categoryName, imageUrl, size, sizes, shopName;
    public transient String summary;
    public Integer reviewRating;
    public String reviewText, reviewedAt;

    public Product product() {
        Product p = new Product(name, price, false);
        p.id = productId;
        p.categoryName = categoryName;
        p.imageUrl = imageUrl;
        p.sizes = sizes;
        return p;
    }

    public static final class Selection {
        public final long productId;
        public final String size;
        public final int quantity;

        public Selection(long id, String size, int quantity) {
            productId = id;
            this.size = size;
            this.quantity = quantity;
        }
    }
}
