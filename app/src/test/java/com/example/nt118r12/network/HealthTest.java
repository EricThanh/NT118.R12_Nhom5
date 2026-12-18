package com.example.nt118r12.network;

import org.junit.Test;
import java.io.IOException;
import java.net.ServerSocket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import static org.junit.Assert.*;

public class HealthTest {
    @Test
    public void serverUnavailableIsReportedAsFailure() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        Api api = new Retrofit.Builder().baseUrl("http://127.0.0.1:" + port + "/")
                .addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);
        CompletableFuture<Throwable> result = new CompletableFuture<>();
        api.health().enqueue(new Callback<Api.Health>() {
            @Override
            public void onResponse(Call<Api.Health> call, Response<Api.Health> response) {
                result.complete(null);
            }

            @Override
            public void onFailure(Call<Api.Health> call, Throwable failure) {
                result.complete(failure);
            }
        });
        assertTrue(result.get(10, TimeUnit.SECONDS) instanceof IOException);
    }
}
