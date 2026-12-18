package com.example.nt118r12;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import com.example.nt118r12.models.Order;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import com.example.nt118r12.seller.OrderDetailsActivity;
import retrofit2.Call;

public final class NotificationCenter {
    private final View anchor;
    private final LifecycleOwner owner;
    private final Api api;
    private final boolean seller;
    private final Context context;
    private Call<Api.Inbox> countRequest;
    private boolean loading;

    public NotificationCenter(View anchor,LifecycleOwner owner,boolean seller) {
        this.anchor = anchor;
        this.owner = owner;
        this.seller = seller;
        context = anchor.getContext();
        api = Network.get(context).api;
        anchor.setOnClickListener(v -> open(1));
        update(0);
    }

    private boolean active() {
        return anchor.isAttachedToWindow() && owner.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED);
    }

    private void update(int count) {
        String label = "Thông báo"+(count==0 ? "" : " ("+count+" chưa đọc)");
        anchor.setContentDescription(label);
        if (!seller) ((TextView)anchor).setText("Cài đặt · "+label);
    }

    public void refresh() {
        anchor.post(() -> {
            if (!active() || loading) return;
            if (countRequest!=null) countRequest.cancel();
            countRequest = api.unread();
            Catalog.request(owner,anchor,countRequest,result -> update(result.unread),() -> {},this::refresh);
        });
    }

    private void open(int page) {
        if (!active() || loading) return;
        if (countRequest!=null) countRequest.cancel();
        loading = true;
        anchor.setEnabled(false);
        if (!seller) ((TextView)anchor).setText("Đang tải thông báo…");
        Catalog.request(owner,anchor,api.notifications(page),result -> {
            loading = false;
            anchor.setEnabled(true);
            update(result.unread);
            if (!active()) return;
            AccountDialog box = new AccountDialog(context,owner,"Thông báo · "+result.unread+" chưa đọc");
            if (seller) box.action("Gửi khuyến mãi",true,() -> {
                box.dismiss();
                promotion();
            });
            if (result.unread>0) box.submit("Đánh dấu tất cả đã đọc",values -> api.readAll(),state -> {
                update(state.unread);
                open(page);
            });
            if (result.items.isEmpty()) box.note("Bạn chưa có thông báo nào.");
            for (Api.Notice n : result.items) {
                String source = n.shopName==null ? "" : " · "+n.shopName;
                box.note(Order.time(n.createdAt)+source);
                box.action((n.readAt==null ? "Chưa đọc · " : "")+n.title,false,() -> {
                    box.dismiss();
                    detail(n,page);
                });
            }
            if (page>1) box.action("Trang trước",false,() -> {box.dismiss();open(page-1);});
            if (result.hasMore) box.action("Trang tiếp",false,() -> {box.dismiss();open(page+1);});
            box.show("Đóng");
        },() -> {
            loading = false;
            anchor.setEnabled(true);
            if (!seller) ((TextView)anchor).setText("Thử tải lại thông báo");
        },() -> open(page));
    }

    private void detail(Api.Notice notice,int page) {
        if (!active()) return;
        if (notice.readAt!=null) {
            display(notice,page);
            return;
        }
        anchor.setEnabled(false);
        Catalog.request(owner,anchor,api.read(notice.id),state -> {
            anchor.setEnabled(true);
            update(state.unread);
            if (active()) display(notice,page);
        },() -> anchor.setEnabled(true),() -> detail(notice,page));
    }

    private void display(Api.Notice notice,int page) {
        AccountDialog detail = new AccountDialog(context,owner,notice.title);
        detail.note(Order.time(notice.createdAt)+(notice.shopName==null ? "" : " · "+notice.shopName));
        detail.note(notice.content);
        if (notice.orderId!=null && notice.orderRole!=null) {
            detail.action("Xem đơn #"+notice.orderId,true,() -> {
                detail.dismiss();
                boolean shopOrder = "seller".equals(notice.orderRole);
                Intent intent = new Intent(context,shopOrder ? OrderDetailsActivity.class : OrderTrackingActivity.class);
                intent.putExtra(shopOrder ? OrderDetailsActivity.EXTRA_ORDER : OrderTrackingActivity.EXTRA_ORDER_ID,
                        notice.orderId.longValue());
                context.startActivity(intent);
            });
        }
        detail.action("Danh sách thông báo",false,() -> {detail.dismiss();open(page);});
        detail.show("Đóng");
    }

    private void promotion() {
        AccountDialog form = new AccountDialog(context,owner,"Gửi khuyến mãi");
        form.note("Thông báo sẽ gửi đến tất cả người đang theo dõi cửa hàng.");
        form.field("title","Tiêu đề",null);
        form.field("content","Nội dung khuyến mãi",null);
        form.submit("Gửi thông báo",api::promote,result -> {
            Toast.makeText(context,result.sent==0 ? "Chưa có người theo dõi. Không gửi thông báo." :
                    "Đã gửi đến "+result.sent+" người theo dõi.",Toast.LENGTH_LONG).show();
            refresh();
        });
        form.show();
    }
}
