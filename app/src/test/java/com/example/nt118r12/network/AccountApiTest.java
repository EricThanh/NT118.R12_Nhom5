package com.example.nt118r12.network;

import org.junit.Test;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class AccountApiTest {
    @Test
    public void temporaryServerRoundTrip() throws Exception {
        String port = System.getenv("NT118_TEST_PORT");
        assumeTrue(port != null && port.matches("[0-9]{1,5}"));
        AtomicReference<String> token = new AtomicReference<>();
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            if (token.get() == null) return chain.proceed(chain.request());
            return chain.proceed(chain.request().newBuilder()
                    .header("Authorization", "Bearer " + token.get()).build());
        }).build();
        Api api = new Retrofit.Builder().baseUrl("http://127.0.0.1:" + port + "/").client(client)
                .addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);
        assertEquals(401, api.me().execute().code());
        Map<String,String> credentials = Map.of("email","java@test.com","password","abc123");
        Api.Auth auth = api.register(Map.of("fullName","Minh Hà","email","java@test.com","password","abc123")).execute().body();
        assertNotNull(auth);
        token.set(auth.token);
        assertEquals("Minh Hà", api.me().execute().body().fullName);
        assertEquals("Hà", api.update(Map.of("fullName","Hà")).execute().body().fullName);
        assertEquals("Shop Hà", api.openShop(Map.of("shopName","Shop Hà")).execute().body().shopName);
        assertTrue(api.addresses().execute().body().isEmpty());
        Api.Address first = api.add(Map.of("recipientName","Hà","recipientPhone","0901234567","addressText","12 Lê Lợi")).execute().body();
        assertEquals(1, first.isDefault);
        assertEquals("13 Lê Lợi", api.edit(first.id, Map.of("addressText","13 Lê Lợi")).execute().body().addressText);
        assertEquals(first.id, api.select(first.id).execute().body().id);
        assertTrue(api.delete(first.id).execute().isSuccessful());
        assertTrue(api.addresses().execute().body().isEmpty());
        assertTrue(api.logout().execute().isSuccessful());
        assertEquals(401, api.me().execute().code());
        token.set(null);
        Api.Auth again = api.login(credentials).execute().body();
        assertEquals("Shop Hà", again.user.shopName);
        assertEquals("Hà", again.user.fullName);
    }
}
