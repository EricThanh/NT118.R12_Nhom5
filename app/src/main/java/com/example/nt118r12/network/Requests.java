package com.example.nt118r12.network;

import android.view.View;
import android.widget.TextView;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;
import java.util.function.Consumer;
import retrofit2.Call;

public final class Requests {
    private Requests() {}

    public static <T> void send(LifecycleOwner owner, View anchor, TextView button, Call<T> call,
                                Consumer<T> done, Runnable retry) {
        send(owner, anchor, button, call, done, retry, () -> {});
    }

    public static <T> void send(LifecycleOwner owner, View anchor, TextView button, Call<T> call,
                                Consumer<T> done, Runnable retry, Runnable onError) {
        if (!button.isEnabled()) return;
        CharSequence label = button.getText();
        button.setEnabled(false);
        button.setText("Đang xử lý…");
        LifecycleEventObserver observer = (source, event) -> {
            if (event == Lifecycle.Event.ON_DESTROY) call.cancel();
        };
        owner.getLifecycle().addObserver(observer);
        call.enqueue(new ApiCallback<T>(anchor, retry) {
            private void finish() {
                owner.getLifecycle().removeObserver(observer);
                button.setEnabled(true);
                button.setText(label);
            }

            @Override
            protected void success(T data) {
                finish();
                done.accept(data);
            }

            @Override
            protected void error(String message) {
                finish();
                onError.run();
                super.error(message);
            }
        });
    }
}
