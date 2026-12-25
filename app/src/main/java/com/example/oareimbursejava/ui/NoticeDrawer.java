package com.example.oareimbursejava.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.example.oareimbursejava.data.AppStore;
import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.model.Models.NotifyItem;

import java.util.ArrayList;
import java.util.List;

public class NoticeDrawer extends FrameLayout {

    private final Host host;
    private final View mask;
    private final LinearLayout panel;
    private final TextView unreadTv;
    private final LinearLayout tabsBox;
    private final LinearLayout listBox;

    public NoticeDrawer(Context ctx, Host host) {
        super(ctx);
        this.host = host;
        setVisibility(View.GONE);
        setClickable(true);

        mask = new View(ctx);
        mask.setBackgroundColor(0x4D18221D);
        mask.setOnClickListener(v -> close());
        addView(mask, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        panel = new LinearLayout(ctx);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Models.CARD);
        panel.setElevation(UiKit.dp(ctx, 12));
        panel.setClickable(true);

        int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        int panelW = Math.min(UiKit.dp(ctx, 380), Math.round(screenW * 0.92f));
        LayoutParams plp = new LayoutParams(panelW, LayoutParams.MATCH_PARENT);
        plp.gravity = Gravity.END;
        addView(panel, plp);

        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 16), UiKit.dp(ctx, 14), UiKit.dp(ctx, 14));
        head.addView(IconFactory.iconView(ctx, "remind", 18, Models.ORANGE));
        TextView title = UiKit.text(ctx, "消息通知", 15.5f, Models.INK, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = UiKit.dp(ctx, 8);
        head.addView(title, tlp);

        TextView readAll = UiKit.btnGhost(ctx, "全部已读", true);
        readAll.setOnClickListener(v -> {
            for (NotifyItem n : host.store().notifies) n.readFlag = true;
            host.store().persistNoticeReads();
            render();
            host.refreshChrome();
            host.toast("已全部标记为已读（本地，后端已读接口二期上线）", false);
        });
        head.addView(readAll);

        unreadTv = UiKit.tag(ctx, "0", "blue");
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        ulp.leftMargin = UiKit.dp(ctx, 6);
        head.addView(unreadTv, ulp);

        TextView closeBtn = UiKit.text(ctx, "✕", 15f, Models.INK_2, true);
        closeBtn.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 4), UiKit.dp(ctx, 6), UiKit.dp(ctx, 4));
        closeBtn.setClickable(true);
        closeBtn.setOnClickListener(v -> close());
        head.addView(closeBtn);
        panel.addView(head);
        panel.addView(UiKit.divider(ctx));

        tabsBox = new LinearLayout(ctx);
        tabsBox.setOrientation(LinearLayout.HORIZONTAL);
        tabsBox.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 10), UiKit.dp(ctx, 18), UiKit.dp(ctx, 10));
        panel.addView(tabsBox);
        panel.addView(UiKit.divider(ctx));

        ScrollView sv = new ScrollView(ctx);
        listBox = new LinearLayout(ctx);
        listBox.setOrientation(LinearLayout.VERTICAL);
        sv.addView(listBox);
        panel.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
    }

    public boolean isOpen() { return getVisibility() == View.VISIBLE; }

    public void open() {
        render();
        setVisibility(View.VISIBLE);
        UiMotion.slideInEnd(mask, panel);
    }

    public void close() {
        if (getVisibility() != View.VISIBLE) return;
        UiMotion.slideOutEnd(mask, panel, () -> setVisibility(View.GONE));
    }

    public void render() {
        Context ctx = getContext();
        AppStore st = host.store();
        List<NotifyItem> all = st.notifies;
        int todoN = 0, unread = 0;
        for (NotifyItem n : all) {
            if (isTodo(n)) todoN++;
            if (!n.readFlag) unread++;
        }
        unreadTv.setText(String.valueOf(unread));

        tabsBox.removeAllViews();
        Object[][] defs = {{"all", "全部", -1}, {"todo", "待办", todoN}, {"system", "系统", -1}};
        for (int i = 0; i < defs.length; i++) {
            String key = (String) defs[i][0];
            LinearLayout pill = UiKit.filterPill(ctx, (String) defs[i][1], (Integer) defs[i][2], key.equals(st.noticeTab), v -> {
                st.noticeTab = key;
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = UiKit.dp(ctx, 6);
            tabsBox.addView(pill, lp);
        }

        List<NotifyItem> shown = new ArrayList<>();
        for (NotifyItem n : all) {
            if ("all".equals(st.noticeTab) || ("todo".equals(st.noticeTab) ? isTodo(n) : !isTodo(n))) {
                shown.add(n);
            }
        }

        listBox.removeAllViews();
        if (shown.isEmpty()) {
            String tip = "todo".equals(st.noticeTab) ? "暂无待办事项" : "system".equals(st.noticeTab) ? "暂无系统通知" : "暂无通知";
            LinearLayout wrap = new LinearLayout(ctx);
            wrap.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 24), UiKit.dp(ctx, 18), UiKit.dp(ctx, 24));
            wrap.addView(UiKit.emptyBox(ctx, "mail", tip, null, null),
                    new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            listBox.addView(wrap);
            return;
        }

        int max = Math.min(20, shown.size());
        for (int i = 0; i < max; i++) {
            NotifyItem n = shown.get(i);
            boolean todo = isTodo(n);
            LinearLayout item = new LinearLayout(ctx);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setBackgroundColor(n.readFlag ? Models.CARD : 0xFFF3F7F2);
            item.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 13), UiKit.dp(ctx, 16), UiKit.dp(ctx, 13));
            item.setClickable(true);
            item.setOnClickListener(v -> {
                if (!n.readFlag) {
                    n.readFlag = true;
                    host.store().persistNoticeReads();
                    host.refreshChrome();
                    render();
                }
                if (todo && host.store().user != null && (host.store().user.isApprover() || !host.store().todoRows.isEmpty())) {
                    close();
                    host.go("approval");
                } else if ("CLAIM".equals(n.bizType) && n.bizId != null) {
                    close();
                    host.go("mine");
                }
            });

            if (!n.readFlag) {
                View dot = new View(ctx);
                dot.setBackground(UiKit.circleBg(ctx, Models.RED, 0, 0));
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(UiKit.dp(ctx, 7), UiKit.dp(ctx, 7));
                dlp.topMargin = UiKit.dp(ctx, 6);
                dlp.rightMargin = UiKit.dp(ctx, 6);
                item.addView(dot, dlp);
            }
            item.addView(UiKit.iconBadge(ctx, todo ? "clipboard" : "message", todo ? "orange" : "blue", 34, 17));

            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.addView(UiKit.text(ctx, n.title, 13f, Models.INK, true), new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            TextView tg = UiKit.tag(ctx, todo ? "待办" : "通知", todo ? "orange" : "blue");
            LinearLayout.LayoutParams tglp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            tglp.leftMargin = UiKit.dp(ctx, 6);
            top.addView(tg, tglp);
            body.addView(top);

            if (n.content != null && !n.content.isEmpty()) {
                TextView desc = UiKit.text(ctx, n.content, 12f, Models.INK_2, false);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                dlp.topMargin = UiKit.dp(ctx, 3);
                body.addView(desc, dlp);
            }
            body.addView(UiKit.text(ctx, Models.fmtTime(n.createdAt), 11f, Models.INK_3, false));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            blp.leftMargin = UiKit.dp(ctx, 10);
            item.addView(body, blp);

            listBox.addView(item);
            listBox.addView(UiKit.divider(ctx));
        }
    }

    private boolean isTodo(NotifyItem n) {
        return n.eventKey != null && n.eventKey.startsWith("todo-");
    }
}
