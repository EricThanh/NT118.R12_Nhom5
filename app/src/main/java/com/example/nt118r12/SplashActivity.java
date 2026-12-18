package com.example.nt118r12;

import android.content.Intent;
import android.os.Bundle;
import androidx.activity.ComponentActivity;
import android.widget.Button;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.ApiCallback;
import com.example.nt118r12.network.Network;
import retrofit2.Call;

public class SplashActivity extends ComponentActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        Button btnRegister = findViewById(R.id.btnRegister);
        Button btnLogin = findViewById(R.id.btnLogin);

        loginLabel = btnLogin.getText();
        btnRegister.setElevation(0);
        btnLogin.setElevation(0);
        btnRegister.setOnClickListener(v -> {
            startActivity(new Intent(SplashActivity.this, RegisterActivity.class));
        });

        btnLogin.setOnClickListener(v -> {
            startActivity(new Intent(SplashActivity.this, LoginActivity.class));
        });
    }

    private Call<?> check;
    private CharSequence loginLabel;

    @Override
    protected void onStart() {
        super.onStart();
        getWindow().getDecorView().post(this::checkServer);
    }

    private void checkServer() {
        if (!getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) return;
        Network network = Network.get(this);
        boolean saved = !network.session.token().isEmpty();
        findViewById(R.id.btnLogin).setEnabled(!saved);
        findViewById(R.id.btnRegister).setEnabled(!saved);
        if (saved) {
            Button login = findViewById(R.id.btnLogin);
            CharSequence label = loginLabel;
            login.setText("Đang kiểm tra phiên…");
            Call<Api.User> session = network.api.me();
            check = session;
            session.enqueue(new ApiCallback<Api.User>(findViewById(android.R.id.content), this::checkServer) {
                @Override
                protected void success(Api.User user) {
                    if (isFinishing()) return;
                    startActivity(new Intent(SplashActivity.this, MainActivity.class));
                    finish();
                }

                @Override
                protected void error(String message) {
                    login.setText(label);
                    login.setEnabled(true);
                    findViewById(R.id.btnRegister).setEnabled(true);
                    if (!network.session.token().isEmpty()) super.error(message);
                }
            });
            return;
        }
        Call<Api.Health> health = network.api.health();
        check = health;
        health.enqueue(new ApiCallback<Api.Health>(findViewById(android.R.id.content), this::checkServer) {
            @Override
            protected void success(Api.Health data) {
                if (!"ok".equals(data.status)) error("Máy chủ chưa sẵn sàng.");
            }
        });
    }

    @Override
    protected void onStop() {
        if (check != null) check.cancel();
        super.onStop();
    }
}
