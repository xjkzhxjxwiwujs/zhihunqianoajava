package com.example.oareimbursejava.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.oareimbursejava.model.Models;

import java.util.ArrayList;
import java.util.List;

/**
 * 1:1 复刻新手分步聚光灯引导（.tour-overlay / .tour-spot / .tour-card）。
 */
public class TourOverlay extends FrameLayout {

    private static class Step {
        final String targetKey;
        final String title;
        final String text;
        Step(String targetKey, String title, String text) {
            this.targetKey = targetKey;
            this.title = title;
            this.text = text;
        }
    }

    private final Host host;
    private final SpotlightMask maskView;
    private final LinearLayout card;
    private final TextView stepNoTv, titleTv, textTv, prevBtn, nextBtn;
    private final LinearLayout dotsBox;

    private final List<Step> steps = new ArrayList<>();
    private int index = 0;

    public TourOverlay(Context ctx, Host host) {
        super(ctx);
        this.host = host;
        setVisibility(View.GONE);
        setClickable(true);

        maskView = new SpotlightMask(ctx);
        addView(maskView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE, 1f, 14f));
        card.setElevation(UiKit.dp(ctx, 14));
        card.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 16), UiKit.dp(ctx, 18), UiKit.dp(ctx, 14));

        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        stepNoTv = UiKit.tag(ctx, "第 1 / 5 步", "blue");
        head.addView(stepNoTv);
        View sp = new View(ctx);
        head.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView skip = UiKit.text(ctx, "跳过引导", 12f, Models.INK_3, false);
        skip.setClickable(true);
        skip.setOnClickListener(v -> finish());
        head.addView(skip);
        card.addView(head);

        titleTv = UiKit.text(ctx, "", 15f, Models.INK, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        tlp.topMargin = UiKit.dp(ctx, 10);
        card.addView(titleTv, tlp);

        textTv = UiKit.text(ctx, "", 13f, Models.INK_2, false);
        textTv.setLineSpacing(UiKit.dp(ctx, 3), 1f);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        pLp.topMargin = UiKit.dp(ctx, 7);
        card.addView(textTv, pLp);

        LinearLayout foot = new LinearLayout(ctx);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        flp.topMargin = UiKit.dp(ctx, 14);

        dotsBox = new LinearLayout(ctx);
        dotsBox.setOrientation(LinearLayout.HORIZONTAL);
        foot.addView(dotsBox, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        prevBtn = UiKit.btnGhost(ctx, "上一步", true);
        prevBtn.setOnClickListener(v -> {
            if (index > 0) { index--; show(); }
        });
        foot.addView(prevBtn);

        nextBtn = UiKit.btnPrimary(ctx, "下一步", true);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        nlp.leftMargin = UiKit.dp(ctx, 8);
        nextBtn.setOnClickListener(v -> {
            if (index < steps.size() - 1) { index++; show(); }
            else finish();
        });
        foot.addView(nextBtn, nlp);
        card.addView(foot, flp);

        LayoutParams clp = new LayoutParams(Math.min(UiKit.dp(ctx, 340), ctx.getResources().getDisplayMetrics().widthPixels - UiKit.dp(ctx, 32)),
                LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM;
        clp.bottomMargin = UiKit.dp(ctx, 40);
        addView(card, clp);
    }

    public boolean isOpen() { return getVisibility() == View.VISIBLE; }

    public void maybeStart() {
        if (host.store().user == null || host.store().hasSeenTour()) return;
        start();
    }

    public void start() {
        if (!"dashboard".equals(host.store().page)) host.go("dashboard");
        steps.clear();
        steps.add(new Step("processBoard", "报销进程看板",
                "所有进行中的单据按审批节点展示：当前卡在谁手里、是否超时、金额多少，进工作台一眼就能看到。"));
        steps.add(new Step("menu", "发起报销",
                "一期支持「出差申请」和「差旅报销」：先申请出差，审批通过后再关联报销，系统自动匹配审批链路，不用再问该找谁签字。"));
        steps.add(new Step("dashStats", "报销数据统计",
                "我的单据、审批中、已通过、退回/驳回数量实时汇总，每个数字点进去就是对应筛选列表。"));
        if (host.store().user != null && host.store().user.isApprover()) {
            steps.add(new Step("menu", "审批中心",
                    "待你审批的单据集中在这里，超时单据自动置顶；通过、退回、驳回都会记录审批意见，全程留痕。"));
        }
        if (host.store().user != null && host.store().user.isFinance()) {
            steps.add(new Step("menu", "财务看板",
                    "财务复核台账、KPI 汇总在这里，支持导出 Excel / CSV / JSON，发票需逐张确认占用。"));
        }
        steps.add(new Step("bell", "通知与公告",
                "审批进度、待办提醒和系统公告都会推送到铃铛里，红色角标代表未读消息；首页「通知与公告」点「更多」也能打开。"));
        steps.add(new Step("shield", "帮助中心",
                "常见问题、报销规范和操作指引都在这里。忘记流程也没关系，随时点右上角盾牌图标重新观看本引导。"));

        index = 0;
        setVisibility(View.VISIBLE);
        post(this::show);
    }

    private void show() {
        if (steps.isEmpty()) { finish(); return; }
        Context ctx = getContext();
        Step st = steps.get(index);
        stepNoTv.setText("第 " + (index + 1) + " / " + steps.size() + " 步");
        titleTv.setText(st.title);
        textTv.setText(st.text);
        prevBtn.setEnabled(index > 0);
        prevBtn.setAlpha(index > 0 ? 1f : 0.4f);
        nextBtn.setText(index == steps.size() - 1 ? "开始使用" : "下一步");

        dotsBox.removeAllViews();
        for (int i = 0; i < steps.size(); i++) {
            View d = new View(ctx);
            boolean on = i == index;
            d.setBackground(UiKit.roundBg(ctx, on ? Models.PRIMARY : Models.LINE_2, 0, 0, 4f));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(UiKit.dp(ctx, on ? 18 : 7), UiKit.dp(ctx, 7));
            if (i > 0) dlp.leftMargin = UiKit.dp(ctx, 5);
            dotsBox.addView(d, dlp);
        }

        View target = host.findTourTarget(st.targetKey);
        if (target != null && target.getWidth() > 0 && target.getHeight() > 0) {
            int[] loc = new int[2];
            int[] myLoc = new int[2];
            target.getLocationOnScreen(loc);
            getLocationOnScreen(myLoc);
            int pad = UiKit.dp(ctx, 6);
            RectF r = new RectF(
                    loc[0] - myLoc[0] - pad,
                    loc[1] - myLoc[1] - pad,
                    loc[0] - myLoc[0] + target.getWidth() + pad,
                    loc[1] - myLoc[1] + target.getHeight() + pad
            );
            maskView.setSpot(r);
        } else {
            maskView.setSpot(null);
        }
    }

    public void finish() {
        setVisibility(View.GONE);
        host.store().markTourSeen();
    }

    private static class SpotlightMask extends View {
        private final Paint dimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint clearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private RectF spot;

        SpotlightMask(Context ctx) {
            super(ctx);
            setLayerType(LAYER_TYPE_HARDWARE, null);
            dimPaint.setColor(0x99141E1A);
            clearPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setColor(Models.PRIMARY);
            borderPaint.setStrokeWidth(UiKit.dp(ctx, 2));
        }

        void setSpot(RectF r) {
            this.spot = r;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawRect(0, 0, getWidth(), getHeight(), dimPaint);
            if (spot != null) {
                float rad = UiKit.dp(getContext(), 10);
                canvas.drawRoundRect(spot, rad, rad, clearPaint);
                canvas.drawRoundRect(spot, rad, rad, borderPaint);
            }
        }
    }
}
