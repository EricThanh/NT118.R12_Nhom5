package com.example.nt118r12.network;

import com.example.nt118r12.models.CartItem;
import com.example.nt118r12.models.Order;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;
import org.junit.Test;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class PurchaseApiTest {
    @Test
    public void cartAndTwoShops() throws Exception {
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
        assertEquals(401,api.cart().execute().code());
        token.set(api.login(Map.of("email","buyer@test.com","password","123456")).execute().body().token);
        CartItem first = api.addCart(new CartItem.Selection(1,"39",1)).execute().body().get(0);
        assertEquals(2,api.quantity(first.id,Map.of("quantity",2)).execute().body().get(0).quantity);
        List<CartItem> rows = api.addBatch(Map.of("items",List.of(new CartItem.Selection(12,"M",1),
                new CartItem.Selection(13,"L",1)))).execute().body();
        assertEquals(3,rows.size());
        assertEquals(2,api.removeCart(rows.get(2).id).execute().body().size());
        Api.Purchase request = new Api.Purchase();
        request.cartItemIds = new long[]{first.id,rows.get(1).id};
        request.voucherCodes = new String[]{"GIAY100","AO50"};
        Api.Bill bill = api.preview(request).execute().body();
        assertEquals(8670000,bill.totalAmount);
        assertEquals(2,bill.shops.size());
        assertEquals(2,api.vouchers().execute().body().size());
        request.quoteHash = bill.quoteHash;
        request.addressId = bill.address.id;
        request.paymentMethod = "ONLINE_DEMO";
        List<Order> orders = api.place(request).execute().body();
        assertEquals(2,orders.size());
        assertTrue(api.cart().execute().body().isEmpty());
        assertEquals(409,api.place(request).execute().code());
        Order order = api.order(orders.get(0).id).execute().body();
        assertEquals("39",order.items.get(0).size);
        assertEquals(4250000,order.items.get(0).price);
        assertTrue(order.canPay());
        assertFalse(api.pay(order.id,Map.of("success",false)).execute().body().paid);
        assertTrue(api.pay(order.id,Map.of("success",true)).execute().body().paid);
        assertEquals(409,api.pay(order.id,Map.of("success",true)).execute().code());
        assertEquals(7,api.orders().execute().body().size());
        assertTrue(api.logout().execute().isSuccessful());
    }
}
