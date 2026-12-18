package com.example.nt118r12;

import android.app.Dialog;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;
import com.example.nt118r12.network.Requests;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import retrofit2.Call;

public final class AccountDialog {
    private final Dialog dialog;
    private final LifecycleOwner owner;
    private final LinearLayout panel;
    private final Map<String, EditText> inputs = new LinkedHashMap<>();
    private final int gap;

    public AccountDialog(Context context, LifecycleOwner owner, String title) {
        this.owner = owner;
        gap = Math.round(context.getResources().getDisplayMetrics().density * 12);
        dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll = new ScrollView(context);
        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(gap * 2, gap, gap * 2, gap * 2);
        scroll.addView(panel);
        dialog.setContentView(scroll);
        TextView heading = new TextView(context);
        heading.setText(title);
        heading.setTextAppearance(android.R.style.TextAppearance_Material_Title);
        add(heading);
        LifecycleEventObserver observer = (source, event) -> {
            if (event == Lifecycle.Event.ON_DESTROY) dialog.dismiss();
        };
        owner.getLifecycle().addObserver(observer);
        dialog.setOnDismissListener(d -> owner.getLifecycle().removeObserver(observer));
    }

    private void add(View view) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = gap;
        panel.addView(view, params);
    }

    public void field(String key, String label, String initial) {
        EditText input = new EditText(panel.getContext());
        input.setHint(label);
        input.setContentDescription(label);
        input.setSingleLine();
        input.setInputType(key.toLowerCase(java.util.Locale.ROOT).contains("phone") ? InputType.TYPE_CLASS_PHONE :
                key.equals("email") ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS :
                InputType.TYPE_CLASS_TEXT);
        input.setBackgroundResource(R.drawable.bg_input);
        input.setPadding(gap,gap,gap,gap);
        input.setText(initial);
        inputs.put(key, input);
        add(input);
    }

    public String value(String key) {
        return inputs.get(key).getText().toString().trim();
    }

    public void note(String value) {
        TextView note = new TextView(panel.getContext());
        note.setText(value);
        add(note);
    }

    public void action(String label, boolean primary, Runnable task) {
        AppCompatButton button = new AppCompatButton(panel.getContext());
        button.setStateListAnimator(null);
        button.setElevation(0);
        button.setAllCaps(false);
        button.setBackgroundResource(primary ? R.drawable.bg_btn_primary : R.drawable.bg_btn_outline_primary);
        button.setTextColor(ContextCompat.getColor(panel.getContext(), primary ? R.color.white : R.color.primary));
        button.setText(label);
        button.setOnClickListener(v -> task.run());
        add(button);
    }

    public <T> void submit(String label, Function<Map<String,String>, Call<T>> request, Consumer<T> done) {
        action(label, true, () -> {});
        TextView button = (TextView) panel.getChildAt(panel.getChildCount() - 1);
        button.setOnClickListener(v -> {
            Map<String,String> values = new LinkedHashMap<>();
            for (Map.Entry<String,EditText> entry : inputs.entrySet())
                values.put(entry.getKey(), entry.getValue().getText().toString().trim());
            Call<T> call;
            try {
                call = request.apply(values);
            } catch (IllegalArgumentException error) {
                android.widget.Toast.makeText(panel.getContext(),error.getMessage(),android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            dialog.setCancelable(false);
            for (int i = 0; i < panel.getChildCount(); i++) {
                View child = panel.getChildAt(i);
                if (child != button) child.setEnabled(false);
            }
            Requests.send(owner, panel, button, call, result -> {
                dialog.dismiss();
                done.accept(result);
            }, button::performClick, this::unlock);
        });
    }

    private void unlock() {
        dialog.setCancelable(true);
        for (int i = 0; i < panel.getChildCount(); i++) panel.getChildAt(i).setEnabled(true);
    }

    public void dismiss() {
        dialog.dismiss();
    }

    public void rating(Integer previous, java.util.function.IntConsumer select) {
        LinearLayout line = new LinearLayout(panel.getContext());
        line.setOrientation(LinearLayout.HORIZONTAL);
        for (int i=1;i<=5;i++) {
            int stars = i;
            AppCompatButton button = new AppCompatButton(panel.getContext());
            button.setStateListAnimator(null);
            button.setElevation(0);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            button.setPadding(0,0,0,0);
            button.setText(i+"★");
            button.setContentDescription(i+" sao");
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,-2,1);
            if (i>1) params.setMarginStart(gap/3);
            line.addView(button,params);
            button.setOnClickListener(v -> {
                if (!line.isEnabled()) return;
                select.accept(stars);
                for (int n=0;n<line.getChildCount();n++) {
                    TextView b = (TextView)line.getChildAt(n);
                    boolean chosen = n==stars-1;
                    b.setSelected(chosen);
                    b.setBackgroundResource(chosen ? R.drawable.bg_btn_primary : R.drawable.bg_btn_outline_primary);
                    b.setTextColor(ContextCompat.getColor(panel.getContext(),chosen ? R.color.white : R.color.primary));
                }
            });
            button.setBackgroundResource(R.drawable.bg_btn_outline_primary);
            button.setTextColor(ContextCompat.getColor(panel.getContext(),R.color.primary));
        }
        add(line);
        if (previous!=null && previous>=1 && previous<=5) line.getChildAt(previous-1).performClick();
    }

    public void show() {
        show("Hủy");
    }

    public void show(String close) {
        action(close, false, dialog::dismiss);
        dialog.show();
        dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
