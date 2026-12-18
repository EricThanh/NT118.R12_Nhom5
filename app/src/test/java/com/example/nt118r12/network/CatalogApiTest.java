package com.example.nt118r12.network;

import com.example.nt118r12.models.Product;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;
import org.junit.Test;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class CatalogApiTest {
    @Test
    public void browseSearchAndInteract() throws Exception {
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
        assertEquals(401,api.categories().execute().code());
        token.set(api.login(Map.of("email","buyer@test.com","password","123456")).execute().body().token);
        assertEquals(10,api.categories().execute().body().size());
        Api.Page first = api.products(Map.of("q","ao so mi","size","M,L","sort","priceAsc","limit","1")).execute().body();
        assertEquals(2,first.total);
        assertEquals("Áo sơ mi trắng",first.items.get(0).getName());
        assertEquals(320000,first.items.get(0).getPrice(),0);
        assertEquals(1,first.items.get(0).quantity);
        assertEquals(10,api.products(Map.of("q","GIÀY")).execute().body().total);
        Product p = api.product(1).execute().body();
        assertEquals(5,p.rating,0);
        assertEquals(1,p.reviews.size());
        assertEquals(1,p.sold);
        assertFalse(p.similar.isEmpty());
        assertFalse(p.shop.own);
        assertTrue(api.like(p.id).execute().body().isFavorite);
        assertTrue(api.follow(p.sellerId).execute().body().following);
        assertTrue(api.product(1).execute().body().shop.following);
        assertTrue(api.products(Map.of("scope","favorites")).execute().body().items.get(0).isFavorite());
        assertEquals(1,api.products(Map.of("scope","history")).execute().body().total);
        assertFalse(api.unlike(p.id).execute().body().isFavorite);
        assertFalse(api.unfollow(p.sellerId).execute().body().following);
        assertTrue(api.clearFavorites().execute().isSuccessful());
        assertTrue(api.logout().execute().isSuccessful());
    }
}
