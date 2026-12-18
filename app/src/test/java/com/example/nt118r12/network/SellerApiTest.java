package com.example.nt118r12.network;

import com.example.nt118r12.models.Product;
import com.example.nt118r12.models.Order;
import java.util.Map;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;
import org.junit.Test;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class SellerApiTest {
    @Test
    public void manageShop() throws Exception {
        String port = System.getenv("NT118_TEST_PORT");
        assumeTrue(port != null && port.matches("[0-9]{1,5}"));
        AtomicReference<String> token = new AtomicReference<>();
        OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
            if (token.get() == null) return chain.proceed(chain.request());
            return chain.proceed(chain.request().newBuilder()
                    .header("Authorization","Bearer " + token.get()).build());
        }).build();
        Api api = new Retrofit.Builder().baseUrl("http://127.0.0.1:" + port + "/").client(http)
                .addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);
        token.set(api.login(Map.of("email","seller1@test.com","password","123456")).execute().body().token);
        assertEquals(11,api.sellerProducts().execute().body().size());
        Product product = api.createProduct(Map.of("name","Mẫu thử","categoryName","Áo nam","price",250000,
                "stockQuantity",10,"sizes",List.of("M","S"),"isActive",false)).execute().body();
        assertEquals("S,M",product.sizes);
        assertEquals(0,api.sellerProduct(product.id).execute().body().isActive);
        assertEquals(4,api.editProduct(product.id,Map.of("stockQuantity",4)).execute().body().stockQuantity);
        assertTrue(api.deleteProduct(product.id).execute().isSuccessful());
        Api.Voucher v = api.createVoucher(Map.of("code","SHOP1","discountAmount",20000,"expiresAt",
                "2099-03-01T00:00:00.000Z")).execute().body();
        assertEquals(0,api.editVoucher(v.id,Map.of("isActive",false)).execute().body().isActive);
        assertTrue(api.sellerVouchers().execute().body().stream().anyMatch(item -> item.id==v.id));
        assertTrue(api.deleteVoucher(v.id).execute().isSuccessful());
        Api.Dashboard before = api.dashboard(0).execute().body();
        assertEquals(7,before.days.size());
        assertEquals(7,api.dashboard(-1).execute().body().days.size());
        assertFalse(api.sellerOrders().execute().body().isEmpty());
        Order o = api.sellerOrder(5).execute().body();
        assertTrue(o.canCancel);
        assertNotNull(o.buyerName);
        assertEquals("CONFIRMED",o.nextStatus);
        for (String status : List.of("CONFIRMED","SHIPPING","COMPLETED")) {
            Order result = api.transition(o.id,Map.of("status",status)).execute().body();
            assertEquals(status,result.status);
        }
        Api.Dashboard after = api.dashboard(0).execute().body();
        assertEquals(before.revenue+o.totalAmount,after.revenue);
        assertFalse(after.best.isEmpty());
        assertEquals(409,api.transition(o.id,Map.of("status","CANCELLED")).execute().code());
        assertTrue(api.logout().execute().isSuccessful());
    }
}
