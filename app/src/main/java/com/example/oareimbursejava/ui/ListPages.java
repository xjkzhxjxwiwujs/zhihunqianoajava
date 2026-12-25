package com.example.oareimbursejava.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.example.oareimbursejava.data.AppStore;
import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.model.Models.ClaimRow;
import com.example.oareimbursejava.model.Models.ClaimTypeInfo;
import com.example.oareimbursejava.model.Models.OcrResultRow;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 包含 5 个业务列表与看板页面，1:1 复刻 index.html 与 app.js：
 * - MinePage（我的单据）
 * - ApprovalPage（审批中心）
 * - FinancePage（财务看板）
 * - FinanceAllPage（财务 · 全部单据）
 * - OcrDebugPage（OCR 调试台）
 */
public final class ListPages {

    private static final int PAGE_SIZE = 10;

    /* ================================================================
       我的单据
       ================================================================ */
    public static class MinePage extends LinearLayout {
        private final Host host;
        private final LinearLayout tabsBox;
        private final LinearLayout listBox;

        public MinePage(Context ctx, Host host) {
            super(ctx);
            this.host = host;
            setOrientation(LinearLayout.VERTICAL);

            addView(UiKit.serifHeading(ctx, "我的单据", 21f));
            TextView sub = UiKit.text(ctx, "展示所有报销单的单号、金额、状态与提交时间，点击任意单据可查看进度详情", 12.5f, Models.INK_3, false);
            LayoutParams slp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            slp.topMargin = UiKit.dp(ctx, 3);
            slp.bottomMargin = UiKit.dp(ctx, 14);
            addView(sub, slp);

            HorizontalScrollView hsv = new HorizontalScrollView(ctx);
            hsv.setHorizontalScrollBarEnabled(false);
            tabsBox = new LinearLayout(ctx);
            tabsBox.setOrientation(LinearLayout.HORIZONTAL);
            hsv.addView(tabsBox);
            LayoutParams tlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            tlp.bottomMargin = UiKit.dp(ctx, 12);
            addView(hsv, tlp);

            listBox = new LinearLayout(ctx);
            listBox.setOrientation(LinearLayout.VERTICAL);
            addView(listBox, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }

        public void render() {
            Context ctx = getContext();
            AppStore st = host.store();
            List<ClaimRow> rows = st.mineRows;

            String[][] tabDefs = {
                    {"all", "全部"}, {"APPROVING", "审批中"}, {"APPROVED", "已通过"},
                    {"RETURNED", "已退回"}, {"REJECTED", "已驳回"}, {"DRAFT", "草稿"}
            };
            tabsBox.removeAllViews();
            for (int i = 0; i < tabDefs.length; i++) {
                String k = tabDefs[i][0];
                int cnt = 0;
                if ("all".equals(k)) cnt = rows.size();
                else for (ClaimRow r : rows) if (k.equals(r.status)) cnt++;
                LinearLayout pill = UiKit.filterPill(ctx, tabDefs[i][1], cnt, k.equals(st.mineTab), v -> {
                    st.mineTab = k;
                    st.pgMine = 1;
                    render();
                });
                LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                if (i > 0) lp.leftMargin = UiKit.dp(ctx, 7);
                tabsBox.addView(pill, lp);
            }

            listBox.removeAllViews();
            String kw = st.mineKw == null ? "" : st.mineKw.trim().toLowerCase(Locale.ROOT);
            List<ClaimRow> filtered = new ArrayList<>();
            for (ClaimRow r : rows) {
                if (!"all".equals(st.mineTab) && !st.mineTab.equals(r.status)) continue;
                if (!kw.isEmpty()) {
                    boolean hit = contains(r.claimNo, kw) || contains(r.reason, kw)
                            || contains(r.typeLabel, kw) || contains(r.applicantName, kw);
                    if (!hit) continue;
                }
                filtered.add(r);
            }

            if (!kw.isEmpty()) {
                LinearLayout kwBar = new LinearLayout(ctx);
                kwBar.setOrientation(LinearLayout.HORIZONTAL);
                kwBar.setGravity(Gravity.CENTER_VERTICAL);
                LayoutParams klp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                klp.bottomMargin = UiKit.dp(ctx, 10);
                kwBar.addView(UiKit.text(ctx, "关键词「" + st.mineKw.trim() + "」：" + filtered.size() + " 条结果", 13f, Models.INK_2, false),
                        new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
                TextView clr = UiKit.text(ctx, "清除搜索", 13f, Models.GREEN, true);
                clr.setClickable(true);
                clr.setOnClickListener(v -> {
                    st.mineKw = null;
                    host.refreshChrome();
                    render();
                });
                kwBar.addView(clr);
                listBox.addView(kwBar, klp);
            }

            if (filtered.isEmpty()) {
                String msg = !kw.isEmpty()
                        ? ("未找到与「" + st.mineKw.trim() + "」相关的单据")
                        : ("暂无相关单据" + ("all".equals(st.mineTab) ? "，点击「发起报销」创建第一张" : ""));
                listBox.addView(UiKit.emptyBox(ctx, "folder", msg, kw.isEmpty() ? "＋ 添加调试数据" : null,
                        v -> host.toast("演示模式已内置示例数据", false)));
                return;
            }

            int pages = Math.max(1, (int) Math.ceil(filtered.size() / (double) PAGE_SIZE));
            if (st.pgMine > pages) st.pgMine = 1;
            int from = (st.pgMine - 1) * PAGE_SIZE;
            int to = Math.min(filtered.size(), from + PAGE_SIZE);
            for (int i = from; i < to; i++) {
                ClaimRow r = filtered.get(i);
                View card = buildClaimListRow(ctx, r, false, host);
                LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                if (i > from) lp.topMargin = UiKit.dp(ctx, 9);
                listBox.addView(card, lp);
            }
            if (filtered.size() > PAGE_SIZE) {
                listBox.addView(UiKit.pagerBar(ctx, "共 " + filtered.size() + " 条 · 第 " + st.pgMine + " / " + pages + " 页",
                        st.pgMine, pages, p -> { st.pgMine = p; render(); }));
            }
        }
    }

    /* ================================================================
       审批中心
       ================================================================ */
    public static class ApprovalPage extends LinearLayout {
        private final Host host;
        private final LinearLayout tabsBox;
        private final LinearLayout listBox;

        public ApprovalPage(Context ctx, Host host) {
            super(ctx);
            this.host = host;
            setOrientation(LinearLayout.VERTICAL);

            addView(UiKit.serifHeading(ctx, "审批中心", 21f));
            TextView sub = UiKit.text(ctx, "待办单据集中处理，支持快速通过 / 驳回，超时单自动置顶催办", 12.5f, Models.INK_3, false);
            LayoutParams slp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            slp.topMargin = UiKit.dp(ctx, 3);
            slp.bottomMargin = UiKit.dp(ctx, 14);
            addView(sub, slp);

            HorizontalScrollView hsv = new HorizontalScrollView(ctx);
            hsv.setHorizontalScrollBarEnabled(false);
            tabsBox = new LinearLayout(ctx);
            tabsBox.setOrientation(LinearLayout.HORIZONTAL);
            hsv.addView(tabsBox);
            LayoutParams tlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            tlp.bottomMargin = UiKit.dp(ctx, 12);
            addView(hsv, tlp);

            listBox = new LinearLayout(ctx);
            listBox.setOrientation(LinearLayout.VERTICAL);
            addView(listBox, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }

        public void render() {
            Context ctx = getContext();
            AppStore st = host.store();
            List<ClaimRow> todos = st.todoRows;
            String me = st.user != null ? st.user.username : null;
            List<AppStore.ProcessedItem> doneList = st.readProcessed(me);
            List<AppStore.CcItem> ccList = st.readCc(me);

            Object[][] tabs = {
                    {"todo", "待我审批", todos.size()},
                    {"done", "已处理", doneList.size()},
                    {"cc",   "抄送我的", ccList.size()}
            };
            tabsBox.removeAllViews();
            for (int i = 0; i < tabs.length; i++) {
                String k = (String) tabs[i][0];
                LinearLayout pill = UiKit.filterPill(ctx, (String) tabs[i][1], (Integer) tabs[i][2], k.equals(st.approvalTab), v -> {
                    st.approvalTab = k;
                    st.pgAppr = 1;
                    render();
                });
                LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                if (i > 0) lp.leftMargin = UiKit.dp(ctx, 7);
                tabsBox.addView(pill, lp);
            }

            listBox.removeAllViews();
            if ("done".equals(st.approvalTab)) {
                if (doneList.isEmpty()) {
                    listBox.addView(UiKit.emptyBox(ctx, "info",
                            "还没有审批记录：去「待我审批」处理一条，这里会自动留下痕迹", null, null));
                    return;
                }
                for (int i = 0; i < doneList.size(); i++) {
                    View card = buildProcessedRow(ctx, doneList.get(i), host);
                    LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                    if (i > 0) lp.topMargin = UiKit.dp(ctx, 9);
                    listBox.addView(card, lp);
                }
                return;
            }
            if ("cc".equals(st.approvalTab)) {
                if (ccList.isEmpty()) {
                    listBox.addView(UiKit.emptyBox(ctx, "info",
                            "暂时没有抄送：审批进度、办结归档会同步到这里", null, null));
                    return;
                }
                for (int i = 0; i < ccList.size(); i++) {
                    View card = buildCcRow(ctx, ccList.get(i), host);
                    LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                    if (i > 0) lp.topMargin = UiKit.dp(ctx, 9);
                    listBox.addView(card, lp);
                }
                return;
            }
            if (todos.isEmpty()) {
                listBox.addView(UiKit.emptyBox(ctx, "todo", "太棒了，所有待办都已处理", null, null));
                return;
            }

            int pages = Math.max(1, (int) Math.ceil(todos.size() / (double) PAGE_SIZE));
            if (st.pgAppr > pages) st.pgAppr = 1;
            int from = (st.pgAppr - 1) * PAGE_SIZE;
            int to = Math.min(todos.size(), from + PAGE_SIZE);
            for (int i = from; i < to; i++) {
                View card = buildClaimListRow(ctx, todos.get(i), true, host);
                LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                if (i > from) lp.topMargin = UiKit.dp(ctx, 9);
                listBox.addView(card, lp);
            }
            if (todos.size() > PAGE_SIZE) {
                listBox.addView(UiKit.pagerBar(ctx, "共 " + todos.size() + " 条 · 第 " + st.pgAppr + " / " + pages + " 页",
                        st.pgAppr, pages, p -> { st.pgAppr = p; render(); }));
            }
        }
    }

    /* ================================================================
       财务看板
       ================================================================ */
    public static class FinancePage extends LinearLayout {
        private final Host host;
        private final LinearLayout kpiBox;
        private final LinearLayout archiveList;

        public FinancePage(Context ctx, Host host) {
            super(ctx);
            this.host = host;
            setOrientation(LinearLayout.VERTICAL);

            addView(UiKit.serifHeading(ctx, "财务看板", 21f));
            TextView sub = UiKit.text(ctx, "审批完成后自动归档，支持查询追溯与单据导出", 12.5f, Models.INK_3, false);
            LayoutParams slp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            slp.topMargin = UiKit.dp(ctx, 3);
            addView(sub, slp);

            // 工具栏：学年选择 + Excel / CSV / JSON 导出
            LinearLayout tools = new LinearLayout(ctx);
            tools.setOrientation(LinearLayout.HORIZONTAL);
            tools.setGravity(Gravity.CENTER_VERTICAL);
            LayoutParams tlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            tlp.topMargin = UiKit.dp(ctx, 12);
            tlp.bottomMargin = UiKit.dp(ctx, 14);

            Spinner yearSp = new Spinner(ctx);
            ArrayAdapter<String> yAd = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_item, Arrays.asList("2026 学年", "2025 学年"));
            yAd.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            yearSp.setAdapter(yAd);
            yearSp.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE_2, 1f, 8f));
            yearSp.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 5), UiKit.dp(ctx, 8), UiKit.dp(ctx, 5));
            tools.addView(yearSp);

            String[][] exps = {{"excel", "↓ Excel"}, {"csv", "↓ CSV"}, {"json", "↓ JSON"}};
            for (String[] ex : exps) {
                TextView b = UiKit.btnGhost(ctx, ex[1], true);
                LayoutParams blp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                blp.leftMargin = UiKit.dp(ctx, 6);
                b.setOnClickListener(v -> {
                    try {
                        File f = host.store().exportFinance(ex[0]);
                        String lab = "excel".equals(ex[0]) ? "Excel" : "csv".equals(ex[0]) ? "CSV" : "JSON";
                        host.toast(lab + " 已导出\n" + f.getAbsolutePath(), false);
                    } catch (Exception e) {
                        host.toast("导出失败：" + e.getMessage(), true);
                    }
                });
                tools.addView(b, blp);
            }
            addView(tools, tlp);

            kpiBox = new LinearLayout(ctx);
            kpiBox.setOrientation(LinearLayout.VERTICAL);
            addView(kpiBox);

            // 三个统计占位面板（严格对照 app.js renderFinance）
            addView(chartPlaceholderPanel(ctx, "月度报销金额趋势", "月度趋势统计将于二期上线"));
            addView(chartPlaceholderPanel(ctx, "报销类型分布", "报销类型分布统计将于二期上线"));
            addView(chartPlaceholderPanel(ctx, "部门报销金额 TOP 5", "部门报销统计将于二期上线"));

            // 最近归档单据面板
            LinearLayout archPanel = UiKit.panel(ctx);
            LayoutParams apLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            apLp.topMargin = UiKit.dp(ctx, 14);
            LinearLayout ah = new LinearLayout(ctx);
            ah.setOrientation(LinearLayout.HORIZONTAL);
            ah.setGravity(Gravity.CENTER_VERTICAL);
            ah.addView(UiKit.text(ctx, "最近归档单据", 15.5f, Models.INK, true), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            TextView allLink = UiKit.text(ctx, "查看全部 →", 12.5f, Models.PRIMARY, false);
            allLink.setClickable(true);
            allLink.setOnClickListener(v -> host.go("financeAll"));
            ah.addView(allLink);
            archPanel.addView(ah);

            archiveList = new LinearLayout(ctx);
            archiveList.setOrientation(LinearLayout.VERTICAL);
            LayoutParams alLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            alLp.topMargin = UiKit.dp(ctx, 10);
            archPanel.addView(archiveList, alLp);
            addView(archPanel, apLp);
        }

        public void render() {
            Context ctx = getContext();
            List<ClaimRow> rows = host.store().financeRows;
            double total = 0;
            int approved = 0, approving = 0;
            for (ClaimRow r : rows) {
                if (r.amount != null) total += r.amount;
                if ("APPROVED".equals(r.status)) approved++;
                else if ("APPROVING".equals(r.status)) approving++;
            }
            String[][] kpis = {
                    {"报销单据总量", rows.size() + " 笔", "后端实时数据"},
                    {"已通过", approved + " 笔", ""},
                    {"审批中", approving + " 笔", ""},
                    {"合计金额", rows.isEmpty() ? "—" : Models.money(total), "按费用明细汇总"}
            };
            kpiBox.removeAllViews();
            for (int i = 0; i < kpis.length; i += 2) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                for (int j = 0; j < 2; j++) {
                    String[] k = kpis[i + j];
                    LinearLayout card = UiKit.panel(ctx);
                    card.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 14), UiKit.dp(ctx, 14), UiKit.dp(ctx, 14));
                    card.addView(UiKit.text(ctx, k[0], 12f, Models.INK_3, false));
                    TextView num = UiKit.text(ctx, k[1], 19f, Models.INK, true);
                    LayoutParams nlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                    nlp.topMargin = UiKit.dp(ctx, 5);
                    card.addView(num, nlp);
                    if (!k[2].isEmpty()) card.addView(UiKit.text(ctx, k[2], 11f, Models.INK_3, false));
                    LayoutParams clp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                    if (j == 1) clp.leftMargin = UiKit.dp(ctx, 10);
                    row.addView(card, clp);
                }
                LayoutParams rlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                if (i > 0) rlp.topMargin = UiKit.dp(ctx, 10);
                kpiBox.addView(row, rlp);
            }

            archiveList.removeAllViews();
            if (rows.isEmpty()) {
                archiveList.addView(UiKit.emptyBox(ctx, "grid", "暂无差旅报销单据", null, null));
                return;
            }
            int max = Math.min(5, rows.size());
            for (int i = 0; i < max; i++) {
                archiveList.addView(buildFinanceTableRow(ctx, rows.get(i), host));
                if (i < max - 1) archiveList.addView(UiKit.divider(ctx));
            }
        }

        private LinearLayout chartPlaceholderPanel(Context ctx, String title, String desc) {
            LinearLayout p = UiKit.panel(ctx);
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.topMargin = UiKit.dp(ctx, 14);
            p.setLayoutParams(lp);
            p.addView(UiKit.text(ctx, title, 15f, Models.INK, true));
            LinearLayout box = new LinearLayout(ctx);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setBackground(UiKit.dashedBg(ctx, 0xFFF7F5EE, Models.LINE_2, 10f));
            box.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 36), UiKit.dp(ctx, 16), UiKit.dp(ctx, 36));
            box.addView(IconFactory.iconView(ctx, "grid", 28, Models.INK_3));
            TextView tv = UiKit.text(ctx, desc, 12.5f, Models.INK_3, false);
            LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            tlp.topMargin = UiKit.dp(ctx, 8);
            box.addView(tv, tlp);
            LayoutParams blp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            blp.topMargin = UiKit.dp(ctx, 12);
            p.addView(box, blp);
            return p;
        }
    }

    /* ================================================================
       财务 · 全部单据
       ================================================================ */
    public static class FinanceAllPage extends LinearLayout {
        private final Host host;
        private final TextView subTv;
        private final LinearLayout tabsBox;
        private final EditText kwEt;
        private final LinearLayout tableBox;
        private final LinearLayout pagerBox;

        public FinanceAllPage(Context ctx, Host host) {
            super(ctx);
            this.host = host;
            setOrientation(LinearLayout.VERTICAL);

            LinearLayout head = new LinearLayout(ctx);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout hLeft = new LinearLayout(ctx);
            hLeft.setOrientation(LinearLayout.VERTICAL);
            hLeft.addView(UiKit.serifHeading(ctx, "全部差旅报销单据", 20f));
            subTv = UiKit.text(ctx, "共 0 条 · 按提交时间倒序 · 点击行查看详情", 12f, Models.INK_3, false);
            hLeft.addView(subTv);
            head.addView(hLeft, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            TextView back = UiKit.btnGhost(ctx, "← 返回财务看板", true);
            back.setOnClickListener(v -> host.go("finance"));
            head.addView(back);
            addView(head);

            LinearLayout panel = UiKit.panel(ctx);
            LayoutParams plp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            plp.topMargin = UiKit.dp(ctx, 14);

            HorizontalScrollView hsv = new HorizontalScrollView(ctx);
            hsv.setHorizontalScrollBarEnabled(false);
            tabsBox = new LinearLayout(ctx);
            tabsBox.setOrientation(LinearLayout.HORIZONTAL);
            hsv.addView(tabsBox);
            panel.addView(hsv);

            kwEt = new EditText(ctx);
            kwEt.setHint("搜索单号 / 事由 / 申请人");
            kwEt.setHintTextColor(Models.INK_3);
            kwEt.setTextColor(Models.INK);
            kwEt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            kwEt.setSingleLine(true);
            kwEt.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE_2, 1f, 7f));
            kwEt.setPadding(UiKit.dp(ctx, 11), UiKit.dp(ctx, 8), UiKit.dp(ctx, 11), UiKit.dp(ctx, 8));
            kwEt.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    host.store().faKw = s.toString().trim().toLowerCase(Locale.ROOT);
                    host.store().faPage = 1;
                    render();
                }
            });
            LayoutParams klp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            klp.topMargin = UiKit.dp(ctx, 12);
            klp.bottomMargin = UiKit.dp(ctx, 10);
            panel.addView(kwEt, klp);

            tableBox = new LinearLayout(ctx);
            tableBox.setOrientation(LinearLayout.VERTICAL);
            panel.addView(tableBox);

            pagerBox = new LinearLayout(ctx);
            pagerBox.setOrientation(LinearLayout.VERTICAL);
            panel.addView(pagerBox);

            addView(panel, plp);
        }

        public void resetAndRender() {
            host.store().faPage = 1;
            host.store().faTab = "all";
            host.store().faKw = "";
            kwEt.setText("");
            render();
        }

        public void render() {
            Context ctx = getContext();
            AppStore st = host.store();
            List<ClaimRow> sorted = new ArrayList<>(st.financeRows);
            Collections.sort(sorted, (a, b) -> (b.createdAt == null ? "" : b.createdAt).compareTo(a.createdAt == null ? "" : a.createdAt));

            List<ClaimRow> kwRows = new ArrayList<>();
            for (ClaimRow r : sorted) {
                if (!st.faKw.isEmpty()) {
                    if (!contains(r.claimNo, st.faKw) && !contains(r.reason, st.faKw) && !contains(r.applicantName, st.faKw)) continue;
                }
                kwRows.add(r);
            }

            String[][] tabDefs = {
                    {"all", "全部"}, {"APPROVING", "审批中"}, {"APPROVED", "已通过"},
                    {"RETURNED", "已退回"}, {"REJECTED", "已驳回"}, {"DRAFT", "草稿"}
            };
            tabsBox.removeAllViews();
            for (int i = 0; i < tabDefs.length; i++) {
                String k = tabDefs[i][0];
                int cnt = 0;
                if ("all".equals(k)) cnt = kwRows.size();
                else for (ClaimRow r : kwRows) if (k.equals(r.status)) cnt++;
                LinearLayout pill = UiKit.filterPill(ctx, tabDefs[i][1], cnt, k.equals(st.faTab), v -> {
                    st.faTab = k;
                    st.faPage = 1;
                    render();
                });
                LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                if (i > 0) lp.leftMargin = UiKit.dp(ctx, 7);
                tabsBox.addView(pill, lp);
            }

            List<ClaimRow> rows = new ArrayList<>();
            double sum = 0;
            for (ClaimRow r : kwRows) {
                if (!"all".equals(st.faTab) && !st.faTab.equals(r.status)) continue;
                rows.add(r);
                if (r.amount != null) sum += r.amount;
            }
            subTv.setText("共 " + rows.size() + " 条 · 按提交时间倒序 · 点击行查看详情");

            tableBox.removeAllViews();
            pagerBox.removeAllViews();
            if (rows.isEmpty()) {
                String tip = (!st.faKw.isEmpty() || !"all".equals(st.faTab)) ? "没有符合筛选条件的单据" : "暂无差旅报销单据";
                tableBox.addView(UiKit.emptyBox(ctx, "grid", tip, null, null));
                return;
            }
            int pages = Math.max(1, (int) Math.ceil(rows.size() / (double) PAGE_SIZE));
            if (st.faPage > pages) st.faPage = pages;
            int from = (st.faPage - 1) * PAGE_SIZE;
            int to = Math.min(rows.size(), from + PAGE_SIZE);
            for (int i = from; i < to; i++) {
                tableBox.addView(buildFinanceTableRow(ctx, rows.get(i), host));
                if (i < to - 1) tableBox.addView(UiKit.divider(ctx));
            }
            pagerBox.addView(UiKit.pagerBar(ctx, "共 " + rows.size() + " 笔 · 合计 " + Models.money(sum),
                    st.faPage, pages, p -> { st.faPage = p; render(); }));
        }
    }

    /* ================================================================
       OCR 调试台（管理员只读）
       ================================================================ */
    public static class OcrDebugPage extends LinearLayout {
        private final Host host;
        private final LinearLayout rowsBox;

        public OcrDebugPage(Context ctx, Host host) {
            super(ctx);
            this.host = host;
            setOrientation(LinearLayout.VERTICAL);

            LinearLayout head = new LinearLayout(ctx);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout hl = new LinearLayout(ctx);
            hl.setOrientation(LinearLayout.VERTICAL);
            hl.addView(UiKit.serifHeading(ctx, "OCR 调试台", 21f));
            hl.addView(UiKit.text(ctx, "仅管理员可见 · 只读最近识别结果，不展示票面原图与密钥", 12f, Models.INK_3, false));
            head.addView(hl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            TextView ref = UiKit.btnGhost(ctx, "刷新", true);
            ref.setOnClickListener(v -> {
                render();
                host.toast("已刷新 OCR 识别记录", false);
            });
            head.addView(ref);
            addView(head);

            LinearLayout panel = UiKit.panel(ctx);
            LayoutParams plp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            plp.topMargin = UiKit.dp(ctx, 14);
            LinearLayout ph = new LinearLayout(ctx);
            ph.setOrientation(LinearLayout.HORIZONTAL);
            ph.setGravity(Gravity.CENTER_VERTICAL);
            ph.addView(UiKit.text(ctx, "最近 OCR 识别记录", 15f, Models.INK, true), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            ph.addView(UiKit.text(ctx, "按时间倒序", 12f, Models.INK_3, false));
            panel.addView(ph);

            rowsBox = new LinearLayout(ctx);
            rowsBox.setOrientation(LinearLayout.VERTICAL);
            LayoutParams rlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            rlp.topMargin = UiKit.dp(ctx, 10);
            panel.addView(rowsBox, rlp);
            addView(panel, plp);
        }

        public void render() {
            Context ctx = getContext();
            rowsBox.removeAllViews();
            List<Models.OcrRecord> list = host.store().readOcrRecords();
            if (list.isEmpty()) {
                rowsBox.addView(UiKit.text(ctx,
                        "还没有识别记录。到「发起报销」上传一张发票，或从侧栏「票据识别」试识别一次，这里就会有留痕。",
                        12.5f, Models.INK_3, false));
                return;
            }
            for (int i = 0; i < list.size(); i++) {
                Models.OcrRecord r = list.get(i);
                boolean ok = "SUCCESS".equals(r.status);
                String colorKey = ok ? "green" : ("FAILED".equals(r.status) ? "red" : "gray");
                LinearLayout card = new LinearLayout(ctx);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE, 1f, 8f));
                card.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 10), UiKit.dp(ctx, 12), UiKit.dp(ctx, 10));

                LinearLayout top = new LinearLayout(ctx);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);
                TextView idTv = UiKit.text(ctx, r.fileName.isEmpty() ? "发票附件" : r.fileName, 12.5f, Models.INK, true);
                top.addView(idTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
                top.addView(UiKit.tag(ctx, ok ? "识别成功" : ("FAILED".equals(r.status) ? "识别失败" : "识别中"), colorKey));
                card.addView(top);

                StringBuilder meta = new StringBuilder();
                meta.append(r.provider.isEmpty() ? "本机" : r.provider);
                meta.append(" · 票号：").append(r.invoiceNo.isEmpty() ? "—" : r.invoiceNo);
                meta.append(" · 票种：").append(r.typeLabel.isEmpty() ? "—" : r.typeLabel);
                meta.append(" · 耗时：").append(r.durationMs).append("ms");
                if (!r.operator.isEmpty()) meta.append(" · 操作人：").append(r.operator);
                TextView mTv = UiKit.text(ctx, meta.toString(), 12f, Models.INK_2, false);
                LayoutParams mlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                mlp.topMargin = UiKit.dp(ctx, 5);
                card.addView(mTv, mlp);

                if (!r.message.isEmpty()) {
                    TextView fTv = UiKit.text(ctx, (ok ? "结果：" : "失败说明：") + r.message,
                            12f, ok ? Models.INK_2 : Models.RED, false);
                    LayoutParams flp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                    flp.topMargin = UiKit.dp(ctx, 3);
                    card.addView(fTv, flp);
                }
                TextView tTv = UiKit.text(ctx, r.createdAt, 11f, Models.INK_3, false);
                LayoutParams tlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                tlp.topMargin = UiKit.dp(ctx, 3);
                card.addView(tTv, tlp);

                LayoutParams clp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                if (i > 0) clp.topMargin = UiKit.dp(ctx, 8);
                rowsBox.addView(card, clp);
            }
        }
    }

    /* ---------------- 公共列表行 ---------------- */
    /** 「抄送我的」卡片：事由 + 知会类型 + 一句话说明 + 单号/申请人/金额 + 来自谁与时间。 */
    private static View buildCcRow(Context ctx, AppStore.CcItem c, Host host) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE, 1f, 10f));
        card.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 12), UiKit.dp(ctx, 14), UiKit.dp(ctx, 12));
        card.setElevation(UiKit.dp(ctx, 1));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = UiKit.text(ctx, c.reason.isEmpty() ? c.claimNo : c.reason, 13.5f, Models.INK, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = UiKit.dp(ctx, 8);
        top.addView(UiKit.tag(ctx, c.kindLabel(), c.kindColor()), tlp);
        card.addView(top);

        TextView desc = UiKit.text(ctx, c.text, 12f, Models.INK_2, false);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = UiKit.dp(ctx, 6);
        card.addView(desc, dlp);

        TextView meta = UiKit.text(ctx, c.claimNo + " · 申请人 " + (c.applicant.isEmpty() ? "—" : c.applicant)
                + " · " + (c.amount > 0 ? Models.money(c.amount) : "—"), 11.5f, Models.INK_3, false);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = UiKit.dp(ctx, 5);
        card.addView(meta, mlp);

        TextView foot = UiKit.text(ctx, (c.fromName.isEmpty() ? "" : "来自 " + c.fromName + " · ") + c.time,
                11f, Models.INK_3, false);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        flp.topMargin = UiKit.dp(ctx, 3);
        card.addView(foot, flp);

        card.setOnClickListener(v -> host.openClaimDrawer(c.claimId));
        return card;
    }

    /** 「已处理」卡片：事由 + 通过/退回/驳回标签 + 单号、申请人、金额 + 处理节点与时间，点开看详情。 */
    private static View buildProcessedRow(Context ctx, AppStore.ProcessedItem p, Host host) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE, 1f, 10f));
        card.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 12), UiKit.dp(ctx, 14), UiKit.dp(ctx, 12));
        card.setElevation(UiKit.dp(ctx, 1));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = UiKit.text(ctx, p.reason.isEmpty() ? p.claimNo : p.reason, 13.5f, Models.INK, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams atlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        atlp.leftMargin = UiKit.dp(ctx, 8);
        top.addView(UiKit.tag(ctx, p.actionLabel(), p.actionColor()), atlp);
        card.addView(top);

        TextView meta = UiKit.text(ctx, p.claimNo + " · 申请人 " + (p.applicant.isEmpty() ? "—" : p.applicant)
                + " · " + Models.money(p.amount), 11.5f, Models.INK_3, false);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = UiKit.dp(ctx, 6);
        card.addView(meta, mlp);

        String foot = (p.node.isEmpty() ? "" : p.node + " · ") + p.operatorName + " · " + p.time
                + (p.comment.isEmpty() ? "" : " · 意见：" + p.comment);
        TextView footTv = UiKit.text(ctx, foot, 11f, Models.INK_3, false);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        flp.topMargin = UiKit.dp(ctx, 4);
        card.addView(footTv, flp);

        card.setOnClickListener(v -> host.openClaimDrawer(p.claimId));
        return card;
    }

    private static View buildClaimListRow(Context ctx, ClaimRow r, boolean isTodo, Host host) {
        ClaimTypeInfo t = Models.TYPES.get(r.claimType);
        Models.StatusInfo st = Models.statusOf(r.status);
        boolean editable = !isTodo && ("DRAFT".equals(r.status) || "RETURNED".equals(r.status));

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE, 1f, 10f));
        card.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 12), UiKit.dp(ctx, 14), UiKit.dp(ctx, 12));
        card.setElevation(UiKit.dp(ctx, 1));
        card.setClickable(true);
        card.setOnClickListener(v -> {
            if (isTodo && r.todoId != null) host.openTodoDrawer(r.todoId);
            else host.openClaimDrawer(r.id);
        });

        LinearLayout main = new LinearLayout(ctx);
        main.setOrientation(LinearLayout.HORIZONTAL);
        main.setGravity(Gravity.CENTER_VERTICAL);
        main.addView(UiKit.iconBadge(ctx, t != null ? t.icon : "doc", t != null ? t.color : "blue", 38, 19));

        LinearLayout info = new LinearLayout(ctx);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView title = UiKit.text(ctx, r.reason.isEmpty() ? r.claimNo : r.reason, 13.5f, Models.INK, true);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(title);
        String subStr = r.claimNo + "  ·  " + r.typeLabel + (isTodo ? ("  ·  申请人：" + r.applicantName) : "");
        info.addView(UiKit.text(ctx, subStr, 11.5f, Models.INK_3, false));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        ilp.leftMargin = UiKit.dp(ctx, 11);
        main.addView(info, ilp);
        card.addView(main);

        LinearLayout foot = new LinearLayout(ctx);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        flp.topMargin = UiKit.dp(ctx, 10);

        foot.addView(UiKit.text(ctx, r.amount != null ? Models.money(r.amount) : "—", 15f, Models.INK, true));
        TextView stTag = UiKit.tag(ctx, isTodo ? "审批中" : st.label, isTodo ? "blue" : st.colorKey);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stLp.leftMargin = UiKit.dp(ctx, 8);
        foot.addView(stTag, stLp);
        if (isTodo && r.timeout) {
            TextView toTag = UiKit.tag(ctx, "已超时", "red");
            LinearLayout.LayoutParams toLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            toLp.leftMargin = UiKit.dp(ctx, 6);
            foot.addView(toTag, toLp);
        }
        View sp = new View(ctx);
        foot.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        if (editable) {
            TextView editBtn = UiKit.btnPrimary(ctx, "继续编辑", true);
            editBtn.setOnClickListener(v -> host.startCreate(r.claimType, r.id));
            foot.addView(editBtn);
        } else {
            foot.addView(UiKit.text(ctx, Models.fmtTime(r.createdAt), 11.5f, Models.INK_3, false));
        }
        card.addView(foot, flp);
        return card;
    }

    private static View buildFinanceTableRow(Context ctx, ClaimRow r, Host host) {
        Models.StatusInfo st = Models.statusOf(r.status);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(UiKit.dp(ctx, 4), UiKit.dp(ctx, 10), UiKit.dp(ctx, 4), UiKit.dp(ctx, 10));
        row.setClickable(true);
        row.setOnClickListener(v -> host.openClaimDrawer(r.id));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = UiKit.text(ctx, r.reason.isEmpty() ? r.claimNo : r.reason, 13f, Models.INK, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView amt = UiKit.text(ctx, r.amount != null ? Models.money(r.amount) : "—", 13.5f, Models.INK, true);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        alp.leftMargin = UiKit.dp(ctx, 8);
        top.addView(amt, alp);
        row.addView(top);

        LinearLayout bot = new LinearLayout(ctx);
        bot.setOrientation(LinearLayout.HORIZONTAL);
        bot.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.topMargin = UiKit.dp(ctx, 4);
        bot.addView(UiKit.text(ctx, r.claimNo + " · " + r.applicantName + " · " + Models.fmtTime(r.createdAt), 11.5f, Models.INK_3, false),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        bot.addView(UiKit.tag(ctx, st.label, st.colorKey));
        row.addView(bot, blp);
        return row;
    }

    private static boolean contains(String v, String kw) {
        return v != null && v.toLowerCase(Locale.ROOT).contains(kw);
    }
}
