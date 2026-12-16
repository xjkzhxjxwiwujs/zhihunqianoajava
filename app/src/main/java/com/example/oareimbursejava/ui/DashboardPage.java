package com.example.oareimbursejava.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.oareimbursejava.data.AppStore;
import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.model.Models.ClaimRow;
import com.example.oareimbursejava.model.Models.ClaimTypeInfo;
import com.example.oareimbursejava.model.Models.NotifyItem;

import java.util.ArrayList;
import java.util.List;

/**
 * 1:1 复刻 index.html [data-page="dashboard"] 与 app.js renderDashboard()。
 */
public class DashboardPage extends LinearLayout {

    private final Host host;
    public final LinearLayout processBoard;
    public final LinearLayout dashStatsBox;
    private final TextView pbSub;
    private final LinearLayout pbLegend;
    private final LinearLayout pbLanes;
    private final TextView dashListTitle;
    private final TextView dashListLink;
    private final LinearLayout dashList;
    private final LinearLayout dashNotice;
    private final LinearLayout typeGrid;

    public DashboardPage(Context ctx, Host host) {
        super(ctx);
        this.host = host;
        setOrientation(LinearLayout.VERTICAL);

        // 1. 报销进程看板（.process-board + 顶部 3dp 墨绿强调线）
        processBoard = new LinearLayout(ctx);
        processBoard.setOrientation(LinearLayout.VERTICAL);
        processBoard.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE, 1f, 12f));
        processBoard.setElevation(UiKit.dp(ctx, 1));

        View accentBar = new View(ctx);
        accentBar.setBackgroundColor(Models.PRIMARY);
        processBoard.addView(accentBar, new LayoutParams(LayoutParams.MATCH_PARENT, UiKit.dp(ctx, 3)));

        LinearLayout pbInner = new LinearLayout(ctx);
        pbInner.setOrientation(LinearLayout.VERTICAL);
        pbInner.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 16), UiKit.dp(ctx, 16), UiKit.dp(ctx, 18));

        pbInner.addView(UiKit.serifHeading(ctx, "报销进程看板", 20f));
        pbSub = UiKit.text(ctx, "正在审批中的单据，实时查看每个流程节点的当前位置", 12.5f, Models.INK_3, false);
        LayoutParams subLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        subLp.topMargin = UiKit.dp(ctx, 3);
        pbInner.addView(pbSub, subLp);

        LinearLayout pbActions = new LinearLayout(ctx);
        pbActions.setOrientation(LinearLayout.HORIZONTAL);
        LayoutParams actLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        actLp.topMargin = UiKit.dp(ctx, 12);
        TextView btnAll = UiKit.btnGhost(ctx, "查看全部单据", false);
        btnAll.setOnClickListener(v -> host.goMine("all"));
        pbActions.addView(btnAll, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        TextView btnCreate = UiKit.btnPrimary(ctx, "+ 发起报销", false);
        btnCreate.setOnClickListener(v -> host.startCreate(null, null));
        LayoutParams bcLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        bcLp.leftMargin = UiKit.dp(ctx, 10);
        pbActions.addView(btnCreate, bcLp);
        pbInner.addView(pbActions, actLp);

        // 筛选标签（当前节点 / 已完成 / 待处理 / 已驳回）
        HorizontalScrollView legendScroll = new HorizontalScrollView(ctx);
        legendScroll.setHorizontalScrollBarEnabled(false);
        pbLegend = new LinearLayout(ctx);
        pbLegend.setOrientation(LinearLayout.HORIZONTAL);
        legendScroll.addView(pbLegend);
        LayoutParams lgLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lgLp.topMargin = UiKit.dp(ctx, 12);
        lgLp.bottomMargin = UiKit.dp(ctx, 12);
        pbInner.addView(legendScroll, lgLp);

        pbLanes = new LinearLayout(ctx);
        pbLanes.setOrientation(LinearLayout.VERTICAL);
        pbInner.addView(pbLanes, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        processBoard.addView(pbInner, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(processBoard, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // 2. 进行中的报销 / 待我审批 面板
        LinearLayout listPanel = UiKit.panel(ctx);
        LayoutParams lpMargin = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lpMargin.topMargin = UiKit.dp(ctx, 14);
        LinearLayout listHead = new LinearLayout(ctx);
        listHead.setOrientation(LinearLayout.HORIZONTAL);
        listHead.setGravity(Gravity.CENTER_VERTICAL);
        dashListTitle = UiKit.text(ctx, "进行中的报销", 15.5f, Models.INK, true);
        listHead.addView(dashListTitle, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        dashListLink = UiKit.text(ctx, "全部单据 →", 12.5f, Models.PRIMARY, false);
        dashListLink.setClickable(true);
        listHead.addView(dashListLink);
        listPanel.addView(listHead);

        dashList = new LinearLayout(ctx);
        dashList.setOrientation(LinearLayout.VERTICAL);
        LayoutParams dlLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        dlLp.topMargin = UiKit.dp(ctx, 12);
        listPanel.addView(dashList, dlLp);
        addView(listPanel, lpMargin);

        // 3. 通知与公告面板
        LinearLayout noticePanel = UiKit.panel(ctx);
        LayoutParams npMargin = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        npMargin.topMargin = UiKit.dp(ctx, 14);
        LinearLayout nHead = new LinearLayout(ctx);
        nHead.setOrientation(LinearLayout.HORIZONTAL);
        nHead.setGravity(Gravity.CENTER_VERTICAL);
        nHead.addView(UiKit.text(ctx, "通知与公告", 15.5f, Models.INK, true), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        TextView moreLink = UiKit.text(ctx, "更多 →", 12.5f, Models.PRIMARY, false);
        moreLink.setClickable(true);
        moreLink.setOnClickListener(v -> host.openNoticeDrawer());
        nHead.addView(moreLink);
        noticePanel.addView(nHead);

        dashNotice = new LinearLayout(ctx);
        dashNotice.setOrientation(LinearLayout.VERTICAL);
        LayoutParams dnLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        dnLp.topMargin = UiKit.dp(ctx, 10);
        noticePanel.addView(dashNotice, dnLp);
        addView(noticePanel, npMargin);

        // 4. 统计卡 2x2（#dashStats）
        dashStatsBox = new LinearLayout(ctx);
        dashStatsBox.setOrientation(LinearLayout.VERTICAL);
        LayoutParams dsLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        dsLp.topMargin = UiKit.dp(ctx, 14);
        addView(dashStatsBox, dsLp);

        // 5. 选择报销类型（#typeGrid）
        LinearLayout bt = UiKit.blockTitle(ctx, "选择报销类型", "按类型自动匹配审批链路");
        LayoutParams btLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        btLp.topMargin = UiKit.dp(ctx, 22);
        btLp.bottomMargin = UiKit.dp(ctx, 12);
        addView(bt, btLp);

        typeGrid = new LinearLayout(ctx);
        typeGrid.setOrientation(LinearLayout.VERTICAL);
        addView(typeGrid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void render() {
        Context ctx = getContext();
        AppStore st = host.store();
        if (st.user == null) return;
        List<ClaimRow> rows = st.mineRows;
        boolean isAp = st.user.isApprover() || !st.todoRows.isEmpty();

        renderPbLegend(ctx, st);
        renderPbLanes(ctx, st, rows, isAp);
        renderDashList(ctx, st, rows, isAp);
        renderDashNotice(ctx, st);
        renderStats(ctx, st, rows, isAp);
        renderTypeGrid(ctx, st);
    }

    private void renderPbLegend(Context ctx, AppStore st) {
        pbLegend.removeAllViews();
        String[][] tabs = {
                {"current", "当前节点"},
                {"done", "已完成"},
                {"todo", "待处理"},
                {"reject", "已驳回"}
        };
        int[] dotColors = {Models.PRIMARY, Models.GREEN, Models.CARD, Models.RED};
        for (int i = 0; i < tabs.length; i++) {
            final String key = tabs[i][0];
            boolean active = key.equals(st.pbFilter);
            LinearLayout pill = new LinearLayout(ctx);
            pill.setOrientation(LinearLayout.HORIZONTAL);
            pill.setGravity(Gravity.CENTER_VERTICAL);
            pill.setBackground(UiKit.roundBg(ctx, active ? Models.PRIMARY : Models.SUBTLE, active ? Models.PRIMARY : Models.LINE_2, 1f, 18f));
            pill.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 5), UiKit.dp(ctx, 12), UiKit.dp(ctx, 5));
            pill.setClickable(true);
            pill.setOnClickListener(v -> {
                st.pbFilter = key;
                render();
            });
            View dot = new View(ctx);
            int strokeColor = "todo".equals(key) ? Models.LINE_2 : (active ? 0x66FFFFFF : 0);
            dot.setBackground(UiKit.circleBg(ctx, dotColors[i], strokeColor, strokeColor == 0 ? 0 : 1.5f));
            LayoutParams dlp = new LayoutParams(UiKit.dp(ctx, 9), UiKit.dp(ctx, 9));
            dlp.rightMargin = UiKit.dp(ctx, 6);
            pill.addView(dot, dlp);
            pill.addView(UiKit.text(ctx, tabs[i][1], 12f, active ? Color.WHITE : Models.INK_2, active));

            LayoutParams plp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) plp.leftMargin = UiKit.dp(ctx, 8);
            pbLegend.addView(pill, plp);
        }
    }

    private void renderPbLanes(Context ctx, AppStore st, List<ClaimRow> rows, boolean isAp) {
        pbLanes.removeAllViews();
        String f = st.pbFilter;
        List<ClaimRow> list = new ArrayList<>();
        boolean isTodoMode = false;
        String prefix = "", countStr = "", suffix = "";

        if ("current".equals(f)) {
            if (isAp && !st.todoRows.isEmpty()) {
                list.addAll(st.todoRows);
                isTodoMode = true;
                prefix = "当前有 "; countStr = String.valueOf(st.todoRows.size()); suffix = " 张单据待您审批，超时单自动置顶";
            } else {
                for (ClaimRow r : rows) if ("APPROVING".equals(r.status)) list.add(r);
                prefix = "当前有 "; countStr = String.valueOf(list.size()); suffix = " 张单据正在审批，点击可查看详情";
            }
        } else if ("done".equals(f)) {
            for (ClaimRow r : rows) if ("APPROVED".equals(r.status)) list.add(r);
            prefix = "共 "; countStr = String.valueOf(list.size()); suffix = " 张单据已办结";
        } else if ("todo".equals(f)) {
            if (isAp) {
                list.addAll(st.todoRows);
                isTodoMode = true;
                prefix = "待您处理的单据共 "; countStr = String.valueOf(list.size()); suffix = " 张";
            } else {
                prefix = "当前账号无待处理任务";
            }
        } else {
            for (ClaimRow r : rows) if ("RETURNED".equals(r.status) || "REJECTED".equals(r.status)) list.add(r);
            prefix = "被退回或驳回的单据共 "; countStr = String.valueOf(list.size()); suffix = " 张，可修改后重新提交";
        }

        SpannableStringBuilder ssb = new SpannableStringBuilder(prefix);
        if (!countStr.isEmpty()) {
            int s = ssb.length();
            ssb.append(countStr);
            ssb.setSpan(new ForegroundColorSpan(Models.PRIMARY), s, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssb.setSpan(new StyleSpan(Typeface.BOLD), s, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssb.append(suffix);
        }
        pbSub.setText(ssb);

        if (list.isEmpty()) {
            String emptyTip = "current".equals(f) ? "当前没有进行中的单据"
                    : "done".equals(f) ? "暂无已完成的单据"
                    : "todo".equals(f) ? (isAp ? "暂无待您处理的单据" : "当前账号无待处理任务")
                    : "暂无被退回或驳回的单据";
            pbLanes.addView(UiKit.emptyBox(ctx, "folder", emptyTip, null, null));
            return;
        }

        int max = Math.min(5, list.size());
        for (int i = 0; i < max; i++) {
            ClaimRow r = list.get(i);
            View lane = buildLaneCard(ctx, r, isTodoMode);
            LayoutParams llp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) llp.topMargin = UiKit.dp(ctx, 10);
            pbLanes.addView(lane, llp);
        }
    }

    private View buildLaneCard(Context ctx, ClaimRow r, boolean isTodoMode) {
        LinearLayout lane = new LinearLayout(ctx);
        lane.setOrientation(LinearLayout.VERTICAL);
        lane.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE, 1f, 10f));
        lane.setPadding(UiKit.dp(ctx, 13), UiKit.dp(ctx, 12), UiKit.dp(ctx, 13), UiKit.dp(ctx, 14));
        lane.setClickable(true);
        lane.setOnClickListener(v -> {
            if (isTodoMode && r.todoId != null) host.openTodoDrawer(r.todoId);
            else host.openClaimDrawer(r.id);
        });

        // 头部行1：类型标签 + 超时标识 + 金额
        LinearLayout head1 = new LinearLayout(ctx);
        head1.setOrientation(LinearLayout.HORIZONTAL);
        head1.setGravity(Gravity.CENTER_VERTICAL);
        String cKey = "TRAVEL_APPLY".equals(r.claimType) ? "blue" : "green";
        head1.addView(UiKit.tag(ctx, r.typeLabel, cKey));
        if (r.timeout) {
            TextView sla = UiKit.tag(ctx, "已超时", "orange");
            LayoutParams slp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            slp.leftMargin = UiKit.dp(ctx, 6);
            head1.addView(sla, slp);
        }
        View spacer = new View(ctx);
        head1.addView(spacer, new LayoutParams(0, 1, 1f));
        head1.addView(UiKit.text(ctx, r.amount != null ? Models.money(r.amount) : "—", 14.5f, Models.INK, true));
        lane.addView(head1);

        // 标题 + 单号时间
        TextView reasonTv = UiKit.text(ctx, r.reason.isEmpty() ? r.claimNo : r.reason, 13.5f, Models.INK, true);
        reasonTv.setMaxLines(2);
        reasonTv.setEllipsize(TextUtils.TruncateAt.END);
        LayoutParams rlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        rlp.topMargin = UiKit.dp(ctx, 6);
        lane.addView(reasonTv, rlp);

        TextView metaTv = UiKit.text(ctx, r.claimNo + "  ·  " + Models.fmtTime(r.createdAt), 11.5f, Models.INK_3, false);
        LayoutParams mlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        mlp.topMargin = UiKit.dp(ctx, 2);
        lane.addView(metaTv, mlp);

        // 横向流程轨道（.pb-track）
        HorizontalScrollView trackScroll = new HorizontalScrollView(ctx);
        trackScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setGravity(Gravity.TOP);
        track.setPadding(0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 2));

        List<String> chain = Models.claimChain(r);
        int idx = r.currentNode != null ? chain.indexOf(r.currentNode) : -1;
        boolean rejected = "REJECTED".equals(r.status) || "RETURNED".equals(r.status);

        track.addView(buildTrackNode(ctx, "done", "✓", "提交", r.applicantName, null));
        for (int i = 0; i < chain.size(); i++) {
            String node = chain.get(i);
            String cls = "todo";
            String sym = "";
            if ("APPROVED".equals(r.status)) { cls = "done"; sym = "✓"; }
            else if (rejected && i == idx) { cls = "reject"; sym = "×"; }
            else if (i < idx) { cls = "done"; sym = "✓"; }
            else if (i == idx) { cls = "current"; sym = "●"; }

            // 连接线
            View line = new View(ctx);
            int lineColor = "done".equals(cls) ? Models.GREEN : "reject".equals(cls) ? Models.RED : Models.LINE_2;
            line.setBackgroundColor(lineColor);
            LayoutParams lineLp = new LayoutParams(UiKit.dp(ctx, 28), UiKit.dp(ctx, 2));
            lineLp.topMargin = UiKit.dp(ctx, 10);
            track.addView(line, lineLp);

            Models.Assignee na = Models.NODE_ASSIGNEE.get(node);
            String who = na != null ? na.name : "";
            String nodeName = ("APPROVED".equals(r.status) && i == chain.size() - 1) ? "已办结" : Models.NODE_LABEL.getOrDefault(node, node);
            String handler = null;
            if ("current".equals(cls)) {
                String hName = (r.currentAssigneeName != null && !r.currentAssigneeName.isEmpty()) ? r.currentAssigneeName : who;
                handler = isTodoMode ? ("待您处理 · " + hName) : hName;
            }
            track.addView(buildTrackNode(ctx, cls, sym, nodeName, "done".equals(cls) ? who : "", handler));
        }

        trackScroll.addView(track);
        lane.addView(trackScroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return lane;
    }

    private LinearLayout buildTrackNode(Context ctx, String cls, String sym, String name, String who, String handler) {
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setMinimumWidth(UiKit.dp(ctx, 64));

        int fill = Models.CARD;
        int stroke = Models.LINE_2;
        int textColor = Models.INK_3;
        if ("done".equals(cls)) { fill = Models.GREEN; stroke = Models.GREEN; textColor = Color.WHITE; }
        else if ("current".equals(cls)) { fill = Models.PRIMARY; stroke = Models.PRIMARY; textColor = Color.WHITE; }
        else if ("reject".equals(cls)) { fill = Models.RED; stroke = Models.RED; textColor = Color.WHITE; }

        TextView dot = new TextView(ctx);
        dot.setText(sym);
        dot.setTextColor(textColor);
        dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        dot.setTypeface(Typeface.DEFAULT_BOLD);
        dot.setGravity(Gravity.CENTER);
        dot.setBackground(UiKit.circleBg(ctx, fill, stroke, 1.5f));
        col.addView(dot, new LayoutParams(UiKit.dp(ctx, 21), UiKit.dp(ctx, 21)));

        int nameColor = "done".equals(cls) ? Models.GREEN : "current".equals(cls) ? Models.PRIMARY : "reject".equals(cls) ? Models.RED : Models.INK_2;
        TextView nameTv = UiKit.text(ctx, name, 11f, nameColor, "done".equals(cls) || "current".equals(cls) || "reject".equals(cls));
        nameTv.setGravity(Gravity.CENTER);
        LayoutParams nlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        nlp.topMargin = UiKit.dp(ctx, 5);
        col.addView(nameTv, nlp);

        if (who != null && !who.isEmpty()) {
            TextView whoTv = UiKit.text(ctx, who, 10f, "done".equals(cls) ? Models.GREEN : Models.INK_3, false);
            whoTv.setGravity(Gravity.CENTER);
            col.addView(whoTv);
        }
        if (handler != null && !handler.isEmpty()) {
            TextView hb = UiKit.text(ctx, handler, 10f, Color.WHITE, true);
            hb.setBackground(UiKit.roundBg(ctx, Models.PRIMARY, 0, 0, 5f));
            hb.setPadding(UiKit.dp(ctx, 7), UiKit.dp(ctx, 2), UiKit.dp(ctx, 7), UiKit.dp(ctx, 2));
            LayoutParams hlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            hlp.topMargin = UiKit.dp(ctx, 4);
            col.addView(hb, hlp);
        }
        return col;
    }

    private void renderDashList(Context ctx, AppStore st, List<ClaimRow> rows, boolean isAp) {
        dashList.removeAllViews();
        boolean showTodo = isAp && !st.todoRows.isEmpty();
        List<ClaimRow> sideList = new ArrayList<>();
        if (showTodo) {
            sideList.addAll(st.todoRows);
            dashListTitle.setText("待我审批");
            dashListLink.setText("全部待办 →");
            dashListLink.setOnClickListener(v -> host.go("approval"));
        } else {
            for (ClaimRow r : rows) if ("APPROVING".equals(r.status)) sideList.add(r);
            dashListTitle.setText("进行中的报销");
            dashListLink.setText("全部单据 →");
            dashListLink.setOnClickListener(v -> host.goMine("all"));
        }

        if (sideList.isEmpty()) {
            dashList.addView(UiKit.emptyBox(ctx, "approved", "当前没有进行中的单据", "＋ 添加调试数据", v -> {
                host.toast("演示模式已内置示例数据", false);
            }));
            return;
        }
        int max = Math.min(4, sideList.size());
        for (int i = 0; i < max; i++) {
            ClaimRow r = sideList.get(i);
            ClaimTypeInfo t = Models.TYPES.get(r.claimType);
            String cKey = t != null ? t.color : "blue";
            LinearLayout item = new LinearLayout(ctx);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE, 1f, 8f));
            item.setPadding(UiKit.dp(ctx, 11), UiKit.dp(ctx, 10), UiKit.dp(ctx, 11), UiKit.dp(ctx, 10));
            item.setClickable(true);
            final boolean todoClick = showTodo;
            item.setOnClickListener(v -> {
                if (todoClick && r.todoId != null) host.openTodoDrawer(r.todoId);
                else host.openClaimDrawer(r.id);
            });

            item.addView(UiKit.iconBadge(ctx, t != null ? t.icon : "doc", cKey, 36, 18));

            LinearLayout mid = new LinearLayout(ctx);
            mid.setOrientation(LinearLayout.VERTICAL);
            TextView title = UiKit.text(ctx, r.reason.isEmpty() ? r.claimNo : r.reason, 13f, Models.INK, true);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            mid.addView(title);
            TextView sub = UiKit.text(ctx, r.claimNo + " · " + r.applicantName + " · " + Models.fmtTime(r.createdAt), 11f, Models.INK_3, false);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            mid.addView(sub);
            LayoutParams mlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            mlp.leftMargin = UiKit.dp(ctx, 10);
            mlp.rightMargin = UiKit.dp(ctx, 8);
            item.addView(mid, mlp);

            LinearLayout right = new LinearLayout(ctx);
            right.setOrientation(LinearLayout.VERTICAL);
            right.setGravity(Gravity.END);
            right.addView(UiKit.text(ctx, r.amount != null ? Models.money(r.amount) : "—", 13.5f, Models.INK, true));
            right.addView(UiKit.text(ctx, showTodo ? "待您处理" : Models.statusOf(r.status).label, 11f, Models.ORANGE, true));
            item.addView(right);

            LayoutParams ilp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) ilp.topMargin = UiKit.dp(ctx, 8);
            dashList.addView(item, ilp);
        }
    }

    private void renderDashNotice(Context ctx, AppStore st) {
        dashNotice.removeAllViews();
        if (st.notifies.isEmpty()) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setClickable(true);
            row.setOnClickListener(v -> host.openNoticeDrawer());
            row.addView(UiKit.text(ctx, "暂无通知：提交或审批单据后会在这里收到消息，点击查看通知中心", 12.5f, Models.INK_3, false));
            dashNotice.addView(row);
            return;
        }
        int max = Math.min(4, st.notifies.size());
        for (int i = 0; i < max; i++) {
            NotifyItem n = st.notifies.get(i);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setClickable(true);
            row.setOnClickListener(v -> host.openNoticeDrawer());

            View dot = new View(ctx);
            dot.setBackground(UiKit.circleBg(ctx, n.readFlag ? Models.LINE_2 : Models.PRIMARY, 0, 0));
            LayoutParams dlp = new LayoutParams(UiKit.dp(ctx, 7), UiKit.dp(ctx, 7));
            dlp.topMargin = UiKit.dp(ctx, 6);
            dlp.rightMargin = UiKit.dp(ctx, 10);
            row.addView(dot, dlp);

            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            body.addView(UiKit.text(ctx, n.title, 13f, Models.INK, true));
            if (n.content != null && !n.content.isEmpty()) {
                TextView p = UiKit.text(ctx, n.content, 12f, Models.INK_2, false);
                LayoutParams plp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                plp.topMargin = UiKit.dp(ctx, 2);
                body.addView(p, plp);
            }
            body.addView(UiKit.text(ctx, Models.fmtTime(n.createdAt), 11f, Models.INK_3, false));
            row.addView(body, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            LayoutParams rlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) rlp.topMargin = UiKit.dp(ctx, 11);
            dashNotice.addView(row, rlp);
        }
    }

    private void renderStats(Context ctx, AppStore st, List<ClaimRow> rows, boolean isAp) {
        dashStatsBox.removeAllViews();
        int approving = 0, approved = 0, retRej = 0, timeout = 0;
        for (ClaimRow r : rows) {
            if ("APPROVING".equals(r.status)) approving++;
            else if ("APPROVED".equals(r.status)) approved++;
            else if ("RETURNED".equals(r.status) || "REJECTED".equals(r.status)) retRej++;
        }
        for (ClaimRow r : st.todoRows) if (r.timeout) timeout++;

        Object[][] stats = isAp ? new Object[][]{
                {"orange", "remind", "待我审批", st.todoRows.size() + " 笔", timeout > 0 ? timeout + " 笔超时" : "", (Runnable) () -> host.go("approval")},
                {"blue",   "doc",    "我的单据", rows.size() + " 笔", "", (Runnable) () -> host.goMine("all")},
                {"green",  "approved","已通过",  approved + " 笔", "", (Runnable) () -> host.goMine("APPROVED")},
                {"red",    "caution","退回 / 驳回", retRej + " 笔", "", (Runnable) () -> host.goMine("RETURNED")}
        } : new Object[][]{
                {"blue",   "doc",    "我的单据", rows.size() + " 笔", "", (Runnable) () -> host.goMine("all")},
                {"orange", "history","审批中",   approving + " 笔", "", (Runnable) () -> host.goMine("APPROVING")},
                {"green",  "approved","已通过",  approved + " 笔", "", (Runnable) () -> host.goMine("APPROVED")},
                {"red",    "caution","退回 / 驳回", retRej + " 笔", "", (Runnable) () -> host.goMine("RETURNED")}
        };

        for (int i = 0; i < stats.length; i += 2) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < 2; j++) {
                Object[] s = stats[i + j];
                LinearLayout card = new LinearLayout(ctx);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE, 1f, 10f));
                card.setPadding(UiKit.dp(ctx, 13), UiKit.dp(ctx, 14), UiKit.dp(ctx, 13), UiKit.dp(ctx, 14));
                card.setElevation(UiKit.dp(ctx, 1));
                card.setClickable(true);
                final Runnable action = (Runnable) s[5];
                card.setOnClickListener(v -> action.run());

                card.addView(UiKit.iconBadge(ctx, (String) s[1], (String) s[0], 40, 20));
                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(UiKit.text(ctx, (String) s[3], 18f, Models.INK, true));
                String lab = (String) s[2];
                String trend = (String) s[4];
                if (!trend.isEmpty()) {
                    SpannableStringBuilder sb = new SpannableStringBuilder(lab + " ");
                    int start = sb.length();
                    sb.append(trend);
                    sb.setSpan(new ForegroundColorSpan(Models.RED), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    TextView ltv = UiKit.text(ctx, "", 11.5f, Models.INK_3, false);
                    ltv.setText(sb);
                    col.addView(ltv);
                } else {
                    col.addView(UiKit.text(ctx, lab, 11.5f, Models.INK_3, false));
                }
                LayoutParams clp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                clp.leftMargin = UiKit.dp(ctx, 10);
                card.addView(col, clp);

                LayoutParams cardLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (j == 1) cardLp.leftMargin = UiKit.dp(ctx, 10);
                row.addView(card, cardLp);
            }
            LayoutParams rlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) rlp.topMargin = UiKit.dp(ctx, 10);
            dashStatsBox.addView(row, rlp);
        }
    }

    private void renderTypeGrid(Context ctx, AppStore st) {
        typeGrid.removeAllViews();
        String idt = st.user != null ? st.user.identity : "teacher";
        int idx = 0;
        for (ClaimTypeInfo t : Models.TYPES.values()) {
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE, 1f, 10f));
            card.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 15), UiKit.dp(ctx, 16), UiKit.dp(ctx, 15));
            card.setElevation(UiKit.dp(ctx, 1));
            card.setClickable(true);
            card.setOnClickListener(v -> host.startCreate(t.code, null));

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(UiKit.iconBadge(ctx, t.icon, t.color, 40, 21));
            TextView title = UiKit.text(ctx, t.label, 15f, Models.INK, true);
            LayoutParams tlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = UiKit.dp(ctx, 12);
            top.addView(title, tlp);
            card.addView(top);

            TextView desc = UiKit.text(ctx, t.desc, 12f, Models.INK_3, false);
            LayoutParams dlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            dlp.topMargin = UiKit.dp(ctx, 8);
            card.addView(desc, dlp);

            View sep = UiKit.divider(ctx);
            LayoutParams slp = new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, UiKit.dp(ctx, 1)));
            slp.topMargin = UiKit.dp(ctx, 10);
            slp.bottomMargin = UiKit.dp(ctx, 8);
            card.addView(sep, slp);

            card.addView(UiKit.text(ctx, t.chainFor(idt), 11.5f, Models.INK_2, false));

            LayoutParams clp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (idx++ > 0) clp.topMargin = UiKit.dp(ctx, 10);
            typeGrid.addView(card, clp);
        }
    }
}
