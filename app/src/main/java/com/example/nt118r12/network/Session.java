package com.example.nt118r12.network;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import com.example.nt118r12.LoginActivity;

public final class Session {
    private final Context app;
    private final SharedPreferences prefs;

    Session(Context context) {
        app = context.getApplicationContext();
        prefs = app.getSharedPreferences("session", Context.MODE_PRIVATE);
    }

    public synchronized String token() {
        return prefs.getString("token", "");
    }

    public synchronized void save(String token) {
        prefs.edit().putString("token", token).apply();
    }

    public synchronized void clear() {
        prefs.edit().clear().apply();
    }

    synchronized void expire(String sent) {
        if (sent.isEmpty() || !sent.equals(token())) return;
        clear();
        new Handler(Looper.getMainLooper()).post(() -> {
            if (token().isEmpty()) {
                app.startActivity(new Intent(app, LoginActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            }
        });
    }
}
