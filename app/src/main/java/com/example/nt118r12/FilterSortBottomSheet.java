package com.example.nt118r12;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.ApiCallback;
import com.example.nt118r12.network.Network;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.slider.RangeSlider;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import retrofit2.Call;

public final class FilterSortBottomSheet {
    private final BottomSheetDialog dialog;
    private final View view;
    private final Api api;
    private final AppCompatButton apply;
    private final RangeSlider price;
    private final Map<String,String> filters;
    private final Map<String,List<String>> groups = new LinkedHashMap<>();
    private final Set<String> sizes = new LinkedHashSet<>();
    private final List<TextView> chips = new ArrayList<>();
    private final int[] categories = {R.id.chipCatRunning,R.id.chipCatLifestyle,R.id.chipCatBasketball,R.id.chipCatTraining};
    private final int[] sorts = {R.id.chipSortNewest,R.id.chipSortPopular,R.id.chipSortBestSeller,R.id.chipSortPriceAsc,R.id.chipSortPriceDesc};
    private final Runnable count = this::count;
    private Call<Api.Page> preview;

    static void show(Fragment fragment, Map<String,String> filters, Consumer<Map<String,String>> accept) {
        View root = fragment.requireView();
        Api api = Network.get(root.getContext()).api;
        Catalog.request(fragment.getViewLifecycleOwner(),root,api.categories(), data -> {
            if (fragment.isResumed()) new FilterSortBottomSheet(fragment, filters, accept, data);
        }, () -> {}, () -> {
            if (fragment.getView() == root) show(fragment,filters,accept);
        });
    }

    private FilterSortBottomSheet(Fragment fragment, Map<String,String> initial,
                                  Consumer<Map<String,String>> accept, List<Api.Category> data) {
        filters = new HashMap<>(initial);
        for (Api.Category category : data) groups.put(category.group,category.sizes);
        if (filters.containsKey("size")) sizes.addAll(Arrays.asList(filters.get("size").split(",")));
        api = Network.get(fragment.requireContext()).api;
        dialog = new BottomSheetDialog(fragment.requireContext());
        view = LayoutInflater.from(fragment.requireContext()).inflate(R.layout.bottom_sheet_filter_sort,null);
        dialog.setContentView(view);
        LifecycleOwner owner = fragment.getViewLifecycleOwner();
        LifecycleEventObserver observer = (source, event) -> {
            if (event == Lifecycle.Event.ON_DESTROY) dialog.dismiss();
        };
        owner.getLifecycle().addObserver(observer);
        dialog.setOnDismissListener(d -> {
            owner.getLifecycle().removeObserver(observer);
            view.removeCallbacks(count);
            if (preview != null) preview.cancel();
        });
        dialog.setOnShowListener(d -> {
            View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                sheet.setBackgroundResource(android.R.color.transparent);
                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(sheet);
                behavior.setSkipCollapsed(true);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        });
        apply = view.findViewById(R.id.btnApplyFilter);
        apply.setElevation(0);
        apply.setStateListAnimator(null);
        apply.setOnClickListener(v -> {
            dialog.dismiss();
            accept.accept(new HashMap<>(filters));
        });
        price = view.findViewById(R.id.sliderPrice);
        price.setValues(Float.parseFloat(filters.getOrDefault("minPrice","0")),
                Float.parseFloat(filters.getOrDefault("maxPrice",String.valueOf(price.getValueTo()))));
        price.addOnChangeListener((slider,value,fromUser) -> priceChanged());
        LinearLayout row = (LinearLayout) view.findViewById(R.id.chipSize39).getParent();
        LinearLayout panel = (LinearLayout) row.getParent();
        ViewGroup colors = (ViewGroup) view.findViewById(R.id.swatchBlack).getParent();
        panel.getChildAt(panel.indexOfChild(colors)-1).setVisibility(View.GONE);
        colors.setVisibility(View.GONE);
        LinearLayout more = new LinearLayout(view.getContext());
        more.setLayoutParams(new LinearLayout.LayoutParams(row.getLayoutParams()));
        panel.addView(more,panel.indexOfChild(row)+1);
        for (int i=0;i<row.getChildCount();i++) chips.add((TextView)row.getChildAt(i));
        for (int i=0;i<4;i++) {
            TextView chip = new TextView(view.getContext());
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,chips.get(0).getTextSize());
            chip.setTypeface(chips.get(0).getTypeface());
            more.addView(chip,new LinearLayout.LayoutParams((LinearLayout.LayoutParams)chips.get(0).getLayoutParams()));
            chips.add(chip);
        }
        int index = 0;
        for (String group : groups.keySet()) {
            TextView chip = view.findViewById(categories[index++]);
            chip.setText(group);
            chip.setOnClickListener(v -> {
                if (group.equals(filters.get("group"))) filters.remove("group");
                else filters.put("group",group);
                sizes.clear();
                refresh();
            });
        }
        for (int i=0;i<sorts.length;i++) {
            String key = ProductListFragment.SORTS[i];
            view.findViewById(sorts[i]).setOnClickListener(v -> {
                filters.put("sort",key);
                filters.remove("scope");
                refresh();
            });
        }
        view.findViewById(R.id.tvReset).setOnClickListener(v -> {
            String q = filters.get("q");
            filters.clear();
            if (q != null) filters.put("q",q);
            sizes.clear();
            price.setValues(price.getValueFrom(),price.getValueTo());
            refresh();
        });
        dialog.show();
        refresh();
    }

    private void refresh() {
        for (int id : categories) {
            TextView chip = view.findViewById(id);
            paint(chip,chip.getText().toString().equals(filters.get("group")));
        }
        for (int i=0;i<sorts.length;i++)
            paint(view.findViewById(sorts[i]),ProductListFragment.SORTS[i].equals(filters.getOrDefault("sort","newest")));
        List<String> available = groups.get(filters.getOrDefault("group","Giày"));
        ((View)chips.get(5).getParent()).setVisibility(available.size()>5 ? View.VISIBLE : View.GONE);
        for (int i=0;i<chips.size();i++) {
            TextView chip = chips.get(i);
            chip.setVisibility(i<available.size() ? View.VISIBLE : View.GONE);
            if (i>=available.size()) continue;
            String size = available.get(i);
            chip.setText(size);
            paint(chip,sizes.contains(size));
            chip.setOnClickListener(v -> {
                if (!sizes.add(size)) sizes.remove(size);
                refresh();
            });
        }
        if (sizes.isEmpty()) filters.remove("size");
        else filters.put("size",android.text.TextUtils.join(",",sizes));
        priceChanged();
    }

    private void paint(TextView chip, boolean selected) {
        chip.setBackgroundResource(selected ? R.drawable.bg_chip_selected : R.drawable.bg_chip_unselected);
        chip.setTextColor(ContextCompat.getColor(view.getContext(),selected ? R.color.white : R.color.text_primary));
    }

    private void priceChanged() {
        int min = Math.round(price.getValues().get(0));
        int max = Math.round(price.getValues().get(1));
        ((TextView)view.findViewById(R.id.tvPriceMin)).setText(MoneyUtil.vnd(min));
        ((TextView)view.findViewById(R.id.tvPriceMax)).setText(MoneyUtil.vnd(max));
        if (min == 0) filters.remove("minPrice");
        else filters.put("minPrice",String.valueOf(min));
        if (max == price.getValueTo()) filters.remove("maxPrice");
        else filters.put("maxPrice",String.valueOf(max));
        if (preview != null) preview.cancel();
        view.removeCallbacks(count);
        apply.setText("Áp dụng");
        view.postDelayed(count,250);
    }

    private void count() {
        if (!dialog.isShowing()) return;
        Map<String,String> params = new HashMap<>(filters);
        params.put("limit","1");
        preview = api.products(params);
        preview.enqueue(new ApiCallback<Api.Page>(view,this::count) {
            @Override
            protected void success(Api.Page result) {
                apply.setText("Hiển thị " + result.total + " kết quả");
            }
        });
    }
}
