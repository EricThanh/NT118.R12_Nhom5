package com.example.nt118r12;

import android.content.Intent;
import android.widget.EditText;
import androidx.activity.ComponentActivity;
import androidx.appcompat.widget.AppCompatButton;
import com.example.nt118r12.network.Network;
import com.example.nt118r12.network.Requests;
import java.util.HashMap;
import java.util.Map;

final class AuthForm {
    static void bind(ComponentActivity screen, boolean register) {
        AppCompatButton button = screen.findViewById(register ? R.id.btnRegisterSubmit : R.id.btnLoginSubmit);
        button.setElevation(0);
        EditText email = screen.findViewById(R.id.etEmail);
        EditText password = screen.findViewById(R.id.etPassword);
        EditText name = register ? screen.findViewById(R.id.etUsername) : null;
        button.setOnClickListener(v -> {
            Map<String, String> data = new HashMap<>();
            if (name != null) {
                if (name.getText().toString().trim().isEmpty()) {
                    name.setError("Vui lòng nhập họ tên.");
                    return;
                }
                data.put("fullName", name.getText().toString().trim());
            }
            String mail = email.getText().toString().trim();
            if (mail.isEmpty()) {
                email.setError("Vui lòng nhập email.");
                return;
            }
            String pass = password.getText().toString();
            if (pass.trim().length() < 6) {
                password.setError("Mật khẩu cần ít nhất 6 ký tự.");
                return;
            }
            data.put("email", mail);
            data.put("password", pass);
            Network net = Network.get(screen);
            Requests.send(screen, button, button, register ? net.api.register(data) : net.api.login(data), auth -> {
                if (screen.isFinishing() || auth.token == null || auth.token.isEmpty()) {
                    if (!screen.isFinishing()) email.setError("Không nhận được phiên đăng nhập.");
                    return;
                }
                net.session.save(auth.token);
                screen.startActivity(new Intent(screen, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            }, button::performClick);
        });
    }
}
