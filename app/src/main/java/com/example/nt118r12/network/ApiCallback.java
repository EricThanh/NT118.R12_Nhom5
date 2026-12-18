package com.example.nt118r12.network;

import android.view.View;
import com.google.android.material.snackbar.Snackbar;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.SocketTimeoutException;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public abstract class ApiCallback<T> implements Callback<T> {
    private final View anchor;
    private final Runnable retry;

    protected ApiCallback(View anchor, Runnable retry) {
        this.anchor = anchor;
        this.retry = retry;
    }

    protected abstract void success(T data);

    protected void error(String message) {
        Snackbar.make(anchor, message, Snackbar.LENGTH_INDEFINITE)
                .setAction("Thử lại", v -> {
                    if (anchor.isAttachedToWindow()) retry.run();
                }).show();
    }

    @Override
    public void onResponse(Call<T> call, Response<T> response) {
        if (call.isCanceled() || !anchor.isAttachedToWindow()) return;
        if (response.isSuccessful()) {
            if (response.body() == null) error("Máy chủ không trả dữ liệu.");
            else success(response.body());
            return;
        }
        String message = response.code() == 401 ? "Vui lòng đăng nhập lại." : "Không thể xử lý yêu cầu.";
        try (ResponseBody body = response.errorBody()) {
            if (body != null) {
                String detail = JsonParser.parseString(body.string()).getAsJsonObject().get("message").getAsString();
                if (!detail.trim().isEmpty()) message = detail;
            }
        } catch (IOException | RuntimeException ignored) {
            message = "Phản hồi từ máy chủ không hợp lệ.";
        }
        error(message);
    }

    @Override
    public void onFailure(Call<T> call, Throwable failure) {
        if (call.isCanceled() || !anchor.isAttachedToWindow()) return;
        error(failure instanceof SocketTimeoutException ? "Máy chủ phản hồi quá chậm."
                : failure instanceof IOException ? "Không kết nối được máy chủ. Hãy kiểm tra mạng và máy chủ."
                : "Không đọc được dữ liệu từ máy chủ.");
    }
}
