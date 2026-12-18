package com.example.nt118r12.network;

import com.example.nt118r12.models.CartItem;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;
import org.junit.Test;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class FeedbackApiTest {
    @Test
    public void reviewAndInbox() throws Exception {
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
        assertEquals(401,api.notifications(1).execute().code());
        String buyer = api.login(Map.of("email","buyer@test.com","password","123456")).execute().body().token;
        String seller = api.login(Map.of("email","seller1@test.com","password","123456")).execute().body().token;
        token.set(buyer);
        CartItem item = api.order(1).execute().body().items.get(0);
        assertEquals(400,api.review(item.id,Map.of("reviewRating",6)).execute().code());
        CartItem saved = api.review(item.id,Map.of("reviewRating",4,"reviewText","Vừa chân")).execute().body();
        assertNotNull(saved.reviewedAt);
        assertEquals("Vừa chân",api.order(1).execute().body().items.get(0).reviewText);
        assertEquals(4,api.product(1).execute().body().rating,0);
        assertTrue(api.review(item.id,Map.of("reviewRating",5)).execute().isSuccessful());
        assertEquals(0,api.readAll().execute().body().unread);
        assertTrue(api.follow(2).execute().isSuccessful());
        token.set(seller);
        assertEquals(404,api.review(item.id,Map.of("reviewRating",1)).execute().code());
        assertEquals(1,api.promote(Map.of("title","Ưu đãi","content","Mã GIAY100")).execute().body().sent);
        token.set(buyer);
        assertEquals(1,api.unread().execute().body().unread);
        Api.Notice notice = api.notifications(1).execute().body().items.get(0);
        assertEquals("PROMOTION",notice.type);
        assertNull(notice.readAt);
        assertEquals(0,api.read(notice.id).execute().body().unread);
        assertTrue(api.unfollow(2).execute().isSuccessful());
        token.set(seller);
        assertEquals(404,api.read(notice.id).execute().code());
        assertEquals(0,api.promote(Map.of("title","Ưu đãi","content","Mã GIAY100")).execute().body().sent);
    }
}
