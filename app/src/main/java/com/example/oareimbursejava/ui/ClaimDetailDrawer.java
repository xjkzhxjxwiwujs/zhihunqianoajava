package com.example.oareimbursejava.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.example.oareimbursejava.data.AppStore;
import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.model.Models.ClaimDetail;
import com.example.oareimbursejava.model.Models.ClaimRow;
import com.example.oareimbursejava.model.Models.ClaimTypeInfo;
import com.example.oareimbursejava.model.Models.ExpenseItem;
import com.example.oareimbursejava.model.Models.InvoiceItem;
import com.example.oareimbursejava.model.Models.LegItem;
import com.example.oareimbursejava.model.Models.PersonItem;
import com.example.oareimbursejava.model.Models.TimelineNode;

import java.io.File;

/**
 * 1:1 复刻单据详情右侧抽屉（.drawer / .dr-head / .dr-amount-box / 发票确认占用 / 时间线 / 审批动作区）。
 */
public class ClaimDetailDrawer extends FrameLayout {

    private final Host host;
    private final LinearLayout drawerPanel;
    private Long openClaimId;
    private Long openTodoId;

    /** 验真要走网络，统一串行执行，避免连点触发 QPS 限流。 */
    private static final java.util.concurrent.ExecutorService VERIFY_POOL =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    /** 抽屉开合序号：用于丢弃过期的关闭动画回调，避免吞掉下一次点击。 */
    private int animSeq = 0;
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());

    public ClaimDetailDrawer(Context ctx, Host host) {
        super(ctx);
        this.host = host;
        setVisibility(View.GONE);
        setClickable(true);

        View mask = new View(ctx);
        mask.setBackgroundColor(0x6118221D);
        mask.setOnClickListener(v -> close());
        addView(mask, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        drawerPanel = new LinearLayout(ctx);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        drawerPanel.setBackgroundColor(Models.CARD);
        drawerPanel.setElevation(UiKit.dp(ctx, 12));
        drawerPanel.setClickable(true);

        int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        int panelW = Math.min(UiKit.dp(ctx, 480), Math.round(screenW * 0.94f));
        LayoutParams plp = new LayoutParams(panelW, LayoutParams.MATCH_PARENT);
        plp.gravity = Gravity.END;
        addView(drawerPanel, plp);
    }

    public boolean isOpen() {
        return getVisibility() == View.VISIBLE;
    }

    /**
     * 关闭抽屉：立即隐藏，不做滑出动画。
     * 之前滑出动画要 220ms 才隐藏，这段时间遮罩还盖在列表上，
     * 用户点下一张卡片会被遮罩吃掉——表现为"第一下点卡片没反应"。
     */
    public void close() {
        if (getVisibility() != View.VISIBLE) return;
        animSeq++;                        // 作废尚未完成的动画回调
        drawerPanel.animate().cancel();
        View mask = getChildAt(0);
        if (mask != null) {
            mask.animate().cancel();
            mask.setAlpha(1f);
            mask.setClickable(true);
        }
        drawerPanel.setTranslationX(0f);
        setClickable(true);
        drawerPanel.setClickable(true);
        setVisibility(View.GONE);
        openClaimId = null;
        openTodoId = null;
    }

    public void openClaim(long claimId) {
        ClaimRow row = host.store().findClaimById(claimId);
        if (row == null) {
            host.toast("单据不存在", true);
            return;
        }
        openClaimId = claimId;
        openTodoId = null;
        render(host.store().buildDetail(row), null);
        reveal();
    }

    public void openTodo(long todoId) {
        ClaimRow row = host.store().findTodoByTodoId(todoId);
        if (row == null) {
            host.toast("待办不存在", true);
            close();
            return;
        }
        openTodoId = todoId;
        openClaimId = row.id;
        render(host.store().buildDetail(row), todoId);
        reveal();
    }

    private void reveal() {
        animSeq++;                        // 作废上一轮尚未完成的关闭回调
        View mask = getChildAt(0);
        if (mask != null) mask.setClickable(true);
        setClickable(true);
        drawerPanel.setClickable(true);
        setVisibility(View.VISIBLE);
        UiMotion.slideInEnd(mask, drawerPanel);
    }

    private void render(ClaimDetail d, Long todoId) {
        Context ctx = getContext();
        AppStore st = host.store();
        drawerPanel.removeAllViews();

        ClaimRow form = d.form;
        boolean isApply = "TRAVEL_APPLY".equals(form.claimType);
        boolean isClaim = !isApply;
        Models.StatusInfo statusInfo = Models.statusOf(form.status);
        ClaimTypeInfo typeInfo = Models.TYPES.get(form.claimType);
        boolean canDecide = todoId != null;
        boolean isFinNode = "FINANCE".equals(form.currentNode) && st.user != null && st.user.isFinance() && isClaim;

        // 头部 .dr-head
        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.TOP);
        head.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 16), UiKit.dp(ctx, 14), UiKit.dp(ctx, 14));
        LinearLayout hl = new LinearLayout(ctx);
        hl.setOrientation(LinearLayout.VERTICAL);
        hl.addView(UiKit.text(ctx, form.reason.isEmpty() ? form.claimNo : form.reason, 15.5f, Models.INK, true));
        String subStr = form.claimNo + " · " + (typeInfo != null ? typeInfo.label : form.typeLabel) + (todoId != null ? " · 待您审批" : "");
        TextView subTv = UiKit.text(ctx, subStr, 12f, Models.INK_3, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp.topMargin = UiKit.dp(ctx, 3);
        hl.addView(subTv, slp);
        head.addView(hl, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = UiKit.text(ctx, "✕", 16f, Models.INK_3, true);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 4), UiKit.dp(ctx, 8), UiKit.dp(ctx, 4));
        closeBtn.setClickable(true);
        closeBtn.setOnClickListener(v -> close());
        head.addView(closeBtn);
        drawerPanel.addView(head);
        drawerPanel.addView(UiKit.divider(ctx));

        // 滚动内容区 .dr-body
        ScrollView sv = new ScrollView(ctx);
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 16), UiKit.dp(ctx, 18), UiKit.dp(ctx, 20));

        // 墨绿金额卡 .dr-amount-box
        LinearLayout amtBox = new LinearLayout(ctx);
        amtBox.setOrientation(LinearLayout.HORIZONTAL);
        amtBox.setGravity(Gravity.CENTER_VERTICAL);
        amtBox.setBackground(UiKit.roundBg(ctx, Models.PRIMARY, 0, 0, 10f));
        amtBox.setPadding(UiKit.dp(ctx, 17), UiKit.dp(ctx, 15), UiKit.dp(ctx, 17), UiKit.dp(ctx, 15));
        LinearLayout amtLeft = new LinearLayout(ctx);
        amtLeft.setOrientation(LinearLayout.VERTICAL);
        amtLeft.addView(UiKit.text(ctx, isApply ? "出差申请" : "报销金额", 12f, 0xD9FFFFFF, false));
        amtLeft.addView(UiKit.text(ctx, isApply ? "—" : Models.money(form.amount), 24f, Color.WHITE, true));
        amtBox.addView(amtLeft, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        TextView stPill = UiKit.text(ctx, statusInfo.label, 12f, Color.WHITE, true);
        stPill.setBackground(UiKit.roundBg(ctx, 0x33FFFFFF, 0, 0, 6f));
        stPill.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 4), UiKit.dp(ctx, 10), UiKit.dp(ctx, 4));
        amtBox.addView(stPill);
        body.addView(amtBox);

        // 基本信息
        body.addView(sectionTitle(ctx, "基本信息"));
        addKv(body, ctx, "单号", form.claimNo);
        addKv(body, ctx, "申请人", d.applicantName);
        addKv(body, ctx, "状态", statusInfo.label);
        addKv(body, ctx, "提交时间", Models.fmtTime(form.createdAt));
        if (isApply) {
            addKv(body, ctx, "关联项目", d.projectCode + " " + d.projectName);
            addKv(body, ctx, "出差事由", form.reason);
            addKv(body, ctx, "出差日期", d.startDate + " 至 " + d.endDate);
            if (d.remark != null && !d.remark.isEmpty()) addKv(body, ctx, "备注", d.remark);

            body.addView(sectionTitle(ctx, "出差人"));
            LinearLayout pBox = tableCard(ctx);
            for (int i = 0; i < d.persons.size(); i++) {
                PersonItem p = d.persons.get(i);
                String nm = (p.guestName != null && !p.guestName.isEmpty()) ? p.guestName : d.applicantName;
                addSimpleRow(pBox, ctx, st.dictLabel("PERSON_TYPE", p.personType), nm, p.isApplicant ? "本人" : "同行");
                if (i < d.persons.size() - 1) pBox.addView(UiKit.divider(ctx));
            }
            body.addView(pBox);

            body.addView(sectionTitle(ctx, "行程安排"));
            LinearLayout lBox = tableCard(ctx);
            for (int i = 0; i < d.legs.size(); i++) {
                LegItem l = d.legs.get(i);
                addSimpleRow(lBox, ctx, l.fromPlace + " → " + l.toPlace, st.dictLabel("TRANSPORT", l.transportCode), l.departDate);
                if (i < d.legs.size() - 1) lBox.addView(UiKit.divider(ctx));
            }
            body.addView(lBox);
        } else {
            addKv(body, ctx, "收款账户", d.payeeBank + " " + d.payeeAccountMasked);
            addKv(body, ctx, "关联申请", d.sourceApplyClaimNo.isEmpty() ? "—" : d.sourceApplyClaimNo);
            addKv(body, ctx, "报销金额", Models.money(form.amount));

            body.addView(sectionTitle(ctx, "费用明细"));
            LinearLayout eBox = tableCard(ctx);
            for (int i = 0; i < d.expenses.size(); i++) {
                ExpenseItem e = d.expenses.get(i);
                String left = st.dictLabel("EXPENSE_TYPE", e.expenseTypeCode) + " · " + e.occurredOn;
                addSimpleRow(eBox, ctx, left, e.remark, Models.money(e.amount));
                if (i < d.expenses.size() - 1) eBox.addView(UiKit.divider(ctx));
            }
            body.addView(eBox);

            LinearLayout invHead = new LinearLayout(ctx);
            invHead.setOrientation(LinearLayout.HORIZONTAL);
            invHead.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams ihlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            ihlp.topMargin = UiKit.dp(ctx, 18);
            ihlp.bottomMargin = UiKit.dp(ctx, 8);
            invHead.addView(UiKit.text(ctx, "发票 / 票据", 12.5f, Models.INK_3, true));
            if (isFinNode) {
                TextView tg = UiKit.tag(ctx, "财务需逐张确认占用", "orange");
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                tlp.leftMargin = UiKit.dp(ctx, 8);
                invHead.addView(tg, tlp);
            }
            body.addView(invHead, ihlp);

            if (d.invoices.isEmpty()) {
                body.addView(UiKit.text(ctx, "暂无发票", 12.5f, Models.INK_3, false));
            } else {
                for (int i = 0; i < d.invoices.size(); i++) {
                    InvoiceItem inv = d.invoices.get(i);
                    LinearLayout row = new LinearLayout(ctx);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE, 1f, 9f));
                    row.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 10), UiKit.dp(ctx, 12), UiKit.dp(ctx, 10));

                    LinearLayout top = new LinearLayout(ctx);
                    top.setOrientation(LinearLayout.HORIZONTAL);
                    top.setGravity(Gravity.CENTER_VERTICAL);
                    top.addView(IconFactory.iconView(ctx, "receipt", 17, Models.PRIMARY));
                    LinearLayout ic = new LinearLayout(ctx);
                    ic.setOrientation(LinearLayout.VERTICAL);
                    ic.addView(UiKit.text(ctx, inv.invoiceNo.isEmpty() ? "未填票号" : inv.invoiceNo, 13f, Models.INK, true));
                    ic.addView(UiKit.text(ctx, (inv.invoiceCode.isEmpty() ? "—" : inv.invoiceCode) + " · " + Models.money(inv.amount) + " · " + (inv.issueDate.isEmpty() ? "—" : inv.issueDate), 11.5f, Models.INK_3, false));
                    LinearLayout.LayoutParams iclp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                    iclp.leftMargin = UiKit.dp(ctx, 9);
                    top.addView(ic, iclp);
                    row.addView(top);
                    addAttachmentThumb(ctx, row, inv, isFinNode);

                    LinearLayout act = new LinearLayout(ctx);
                    act.setOrientation(LinearLayout.HORIZONTAL);
                    act.setGravity(Gravity.CENTER_VERTICAL);
                    LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                    alp.topMargin = UiKit.dp(ctx, 8);

                    boolean occupied = !"PENDING".equals(inv.confirmStatus);
                    if (isFinNode) {
                        TextView verBtn = UiKit.btnGhost(ctx, "验真", true);
                        verBtn.setOnClickListener(v -> runVerify(form.id, inv, todoId, verBtn));
                        act.addView(verBtn);
                    }
                    TextView vTag = verifyTag(ctx, inv);
                    LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                    vlp.leftMargin = isFinNode ? UiKit.dp(ctx, 6) : 0;
                    act.addView(vTag, vlp);
                    if ("FAILED".equals(inv.verifyStatus) && !inv.verifyMessage.isEmpty()) {
                        TextView why = UiKit.text(ctx, inv.verifyMessage, 11f, Models.RED, false);
                        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                        wlp.leftMargin = UiKit.dp(ctx, 6);
                        act.addView(why, wlp);
                    }

                    View sp = new View(ctx);
                    act.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));

                    if (isFinNode) {
                        if (occupied) {
                            act.addView(UiKit.tag(ctx, "占用：已确认", "green"));
                            TextView undo = UiKit.btnGhost(ctx, "撤销", true);
                            LayoutParams ulp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                            ulp.leftMargin = UiKit.dp(ctx, 6);
                            undo.setOnClickListener(v -> {
                                host.toast(host.store().unconfirmInvoice(form.id, inv.id), false);
                                if (todoId != null) openTodo(todoId);
                            });
                            act.addView(undo, ulp);
                        } else {
                            TextView cfBtn = UiKit.btnPrimary(ctx, "确认占用", true);
                            cfBtn.setOnClickListener(v -> tryConfirmInvoice(form.id, inv, todoId));
                            act.addView(cfBtn);
                        }
                    } else if (occupied) {
                        act.addView(UiKit.tag(ctx, "占用：已确认", "green"));
                    }
                    row.addView(act, alp);

                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                    if (i > 0) rlp.topMargin = UiKit.dp(ctx, 8);
                    body.addView(row, rlp);
                }
            }
        }

        // 审批链路时间线
        body.addView(sectionTitle(ctx, "审批链路"));
        for (int i = 0; i < d.timeline.size(); i++) {
            TimelineNode n = d.timeline.get(i);
            body.addView(timelineRow(ctx, n, i < d.timeline.size() - 1));
        }

        sv.addView(body);
        drawerPanel.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        // 底部操作区
        drawerPanel.addView(UiKit.divider(ctx));
        if (canDecide) {
            LinearLayout opBox = new LinearLayout(ctx);
            opBox.setOrientation(LinearLayout.VERTICAL);
            opBox.setBackgroundColor(Models.SUBTLE);
            opBox.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 12), UiKit.dp(ctx, 16), UiKit.dp(ctx, 14));

            EditText opinionEt = new EditText(ctx);
            opinionEt.setHint("审批意见（退回 / 驳回必填）");
            opinionEt.setHintTextColor(Models.INK_3);
            opinionEt.setTextColor(Models.INK);
            opinionEt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            opinionEt.setMinLines(2);
            opinionEt.setGravity(Gravity.TOP);
            opinionEt.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE_2, 1f, 8f));
            opinionEt.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 8), UiKit.dp(ctx, 10), UiKit.dp(ctx, 8));
            opBox.addView(opinionEt, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

            LinearLayout btns = new LinearLayout(ctx);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            blp.topMargin = UiKit.dp(ctx, 10);

            TextView rej = UiKit.btnGhost(ctx, "驳回", false, Models.RED, 0xFFEDD5CF);
            rej.setOnClickListener(v -> doDecide(todoId, "reject", opinionEt.getText().toString()));
            btns.addView(rej, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            TextView ret = UiKit.btnGhost(ctx, "退回", false, Models.ORANGE, 0xFFEBDFC5);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            rlp.leftMargin = UiKit.dp(ctx, 8);
            ret.setOnClickListener(v -> doDecide(todoId, "return", opinionEt.getText().toString()));
            btns.addView(ret, rlp);

            TextView pass = UiKit.btnPrimary(ctx, "✓ 通过", false);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.2f);
            plp.leftMargin = UiKit.dp(ctx, 8);
            pass.setOnClickListener(v -> doDecide(todoId, "pass", opinionEt.getText().toString()));
            btns.addView(pass, plp);
            opBox.addView(btns, blp);

            if (isFinNode) {
                TextView finTip = UiKit.text(ctx, "财务节点通过前，必须逐张确认上方发票已占用", 11.5f, Models.ORANGE, false);
                LinearLayout.LayoutParams ftlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                ftlp.topMargin = UiKit.dp(ctx, 6);
                opBox.addView(finTip, ftlp);

                // 底部固定放一条"发票占用确认"操作条：抽屉内容再长也能直接点，不用往上滚
                opBox.addView(buildFinanceInvoiceBar(ctx, d, todoId));
            }
            drawerPanel.addView(opBox);
        } else {
            LinearLayout foot = new LinearLayout(ctx);
            foot.setOrientation(LinearLayout.VERTICAL);
            foot.setBackgroundColor(Models.SUBTLE);
            foot.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 12), UiKit.dp(ctx, 16), UiKit.dp(ctx, 14));

            if (d.lastReturnComment != null && !d.lastReturnComment.isEmpty()) {
                TextView rt = UiKit.text(ctx, "↩ 最近退回意见：" + d.lastReturnComment, 12f, 0xFF8A6510, false);
                rt.setBackground(UiKit.roundBg(ctx, Models.ORANGE_L, 0xFFE8DFC8, 1f, 8f));
                rt.setPadding(UiKit.dp(ctx, 11), UiKit.dp(ctx, 8), UiKit.dp(ctx, 11), UiKit.dp(ctx, 8));
                LinearLayout.LayoutParams rtlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rtlp.bottomMargin = UiKit.dp(ctx, 10);
                foot.addView(rt, rtlp);
            }

            LinearLayout btns = new LinearLayout(ctx);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            TextView pdfBtn = UiKit.btnGhost(ctx, "↓ 导出 PDF", false);
            pdfBtn.setOnClickListener(v -> {
                try {
                    File f = host.store().exportClaimPdf(form.id);
                    host.toast("PDF 已导出\n" + f.getAbsolutePath(), false);
                    askOpenPdf(f);
                } catch (Exception e) {
                    host.toast("导出失败：" + e.getMessage(), true);
                }
            });
            btns.addView(pdfBtn, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            boolean editable = "DRAFT".equals(form.status) || "RETURNED".equals(form.status);
            if (editable) {
                TextView editBtn = UiKit.btnPrimary(ctx, "继续编辑", false);
                LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                elp.leftMargin = UiKit.dp(ctx, 10);
                editBtn.setOnClickListener(v -> {
                    close();
                    host.startCreate(form.claimType, form.id);
                });
                btns.addView(editBtn, elp);
            }
            foot.addView(btns);
            drawerPanel.addView(foot);
        }
    }

    /** 发票附件复看（P1-OCR-03） */

    /**
     * 财务节点的底部"发票占用"操作条：逐张列出票号 + 验真 + 确认占用。
     * 放在固定底栏里，票面预览再长也不会把按钮挤出可视区（M4 回归发现的问题）。
     */
    private View buildFinanceInvoiceBar(Context ctx, ClaimDetail d, Long todoId) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        blp.topMargin = UiKit.dp(ctx, 8);
        box.setLayoutParams(blp);

        if (d.invoices == null || d.invoices.isEmpty()) return box;

        for (int i = 0; i < d.invoices.size(); i++) {
            InvoiceItem inv = d.invoices.get(i);
            LinearLayout line = new LinearLayout(ctx);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE, 1f, 8f));
            line.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 6), UiKit.dp(ctx, 8), UiKit.dp(ctx, 6));

            String no = inv.invoiceNo == null || inv.invoiceNo.isEmpty() ? ("发票 " + (i + 1)) : inv.invoiceNo;
            TextView noTv = UiKit.text(ctx, no, 11.5f, Models.INK, true);
            noTv.setSingleLine(true);
            line.addView(noTv, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            TextView vTag = verifyTag(ctx, inv);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            vlp.leftMargin = UiKit.dp(ctx, 4);
            line.addView(vTag, vlp);

            TextView verBtn = UiKit.btnGhost(ctx, "验真", true);
            verBtn.setOnClickListener(v -> runVerify(d.form.id, inv, todoId, verBtn));
            LinearLayout.LayoutParams vblp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            vblp.leftMargin = UiKit.dp(ctx, 6);
            line.addView(verBtn, vblp);

            if (!"PENDING".equals(inv.confirmStatus)) {
                line.addView(UiKit.tag(ctx, "占用：已确认", "green"));
                TextView undo = UiKit.btnGhost(ctx, "撤销", true);
                LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                ulp.leftMargin = UiKit.dp(ctx, 6);
                undo.setOnClickListener(v -> {
                    host.toast(host.store().unconfirmInvoice(d.form.id, inv.id), false);
                    if (todoId != null) openTodo(todoId);
                });
                line.addView(undo, ulp);
            } else {
                TextView cfBtn = UiKit.btnPrimary(ctx, "确认占用", true);
                cfBtn.setOnClickListener(v -> tryConfirmInvoice(d.form.id, inv, todoId));
                LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                cblp.leftMargin = UiKit.dp(ctx, 6);
                line.addView(cfBtn, cblp);
            }

            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) llp.topMargin = UiKit.dp(ctx, 6);
            box.addView(line, llp);
        }
        return box;
    }

    /**
     * 发票卡片里补一张附件缩略图：重启 App 后仍能从单据里复看原始票面。
     *
     * @param compact 财务节点传 true：票面压成一行小图 + 提示，避免整块预览把
     *                「验真 / 确认占用」按钮挤出首屏（评审最容易在这一步卡住）。
     */
    private void addAttachmentThumb(Context ctx, LinearLayout row, InvoiceItem inv, boolean compact) {
        if (inv.filePath == null || inv.filePath.trim().isEmpty()) return;
        File f = new File(inv.filePath);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(ctx, 8);
        if (!f.exists() || f.length() <= 0) {
            row.addView(UiKit.text(ctx, "附件已丢失：" + safeName(inv), 11f, Models.RED, false), lp);
            return;
        }
        String mime = inv.mimeType == null ? "" : inv.mimeType.toLowerCase();
        String lower = f.getName().toLowerCase();
        boolean image = mime.startsWith("image/") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".bmp");
        if (!image) {
            TextView open = UiKit.btnGhost(ctx, "查看附件 " + safeName(inv), true);
            open.setOnClickListener(v -> openAttachment(ctx, inv, f));
            row.addView(open, lp);
            return;
        }
        android.widget.ImageView iv = new android.widget.ImageView(ctx);
        iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        iv.setAdjustViewBounds(true);
        android.graphics.Bitmap bm = decodeSampled(f, 900);
        if (bm == null) {
            row.addView(UiKit.text(ctx, "附件存在但无法预览：" + safeName(inv), 11f, Models.ORANGE, false), lp);
            return;
        }
        iv.setImageBitmap(bm);
        iv.setBackground(UiKit.roundBg(ctx, Models.BG, Models.LINE, 1f, 8f));
        iv.setPadding(UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), UiKit.dp(ctx, 4));
        iv.setOnClickListener(v -> showAttachmentDialog(ctx, f));
        if (compact) {
            iv.setAdjustViewBounds(false);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, UiKit.dp(ctx, 74));
            slp.topMargin = UiKit.dp(ctx, 6);
            row.addView(iv, slp);
            TextView more = UiKit.text(ctx, "点票面看大图", 11f, Models.INK_3, false);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            mlp.topMargin = UiKit.dp(ctx, 3);
            row.addView(more, mlp);
            return;
        }
        row.addView(iv, lp);
    }

    private String safeName(InvoiceItem inv) {
        if (inv.fileName != null && !inv.fileName.trim().isEmpty()) return inv.fileName;
        if (inv.filePath != null) {
            int p = inv.filePath.lastIndexOf('/');
            if (p >= 0 && p + 1 < inv.filePath.length()) return inv.filePath.substring(p + 1);
        }
        return "发票附件";
    }

    private android.graphics.Bitmap decodeSampled(File f, int maxSide) {
        try {
            android.graphics.BitmapFactory.Options probe = new android.graphics.BitmapFactory.Options();
            probe.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), probe);
            int sample = 1;
            int side = Math.max(probe.outWidth, probe.outHeight);
            while (side / sample > maxSide * 2) sample *= 2;
            android.graphics.BitmapFactory.Options opt = new android.graphics.BitmapFactory.Options();
            opt.inSampleSize = sample;
            return android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), opt);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 全屏黑底看图，点任意处关闭。 */
    private void showAttachmentDialog(Context ctx, File f) {
        android.app.Dialog dlg = new android.app.Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout wrap = new FrameLayout(ctx);
        wrap.setBackgroundColor(0xFF000000);
        android.widget.ImageView big = new android.widget.ImageView(ctx);
        big.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        android.graphics.Bitmap bm = decodeSampled(f, 2000);
        if (bm != null) big.setImageBitmap(bm);
        wrap.addView(big, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        TextView close = UiKit.text(ctx, "✕ 关闭", 13f, Color.WHITE, true);
        close.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 10), UiKit.dp(ctx, 14), UiKit.dp(ctx, 10));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.TOP | Gravity.RIGHT;
        clp.topMargin = UiKit.dp(ctx, 26);
        clp.rightMargin = UiKit.dp(ctx, 8);
        close.setOnClickListener(v -> dlg.dismiss());
        wrap.addView(close, clp);
        wrap.setOnClickListener(v -> dlg.dismiss());
        dlg.setContentView(wrap);
        dlg.show();
    }

    /** PDF 等非图片附件交给系统应用打开。 */
    private void openAttachment(Context ctx, InvoiceItem inv, File f) {
        try {
            android.net.Uri uri = androidx.core.content.FileProvider.getUriForFile(
                    ctx, ctx.getPackageName() + ".fileprovider", f);
            android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_VIEW);
            String mime = (inv.mimeType == null || inv.mimeType.trim().isEmpty()) ? "*/*" : inv.mimeType;
            it.setDataAndType(uri, mime);
            it.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(it);
        } catch (Throwable t) {
            host.toast("没有能打开该附件的应用，附件位置：" + f.getName(), true);
        }
    }

    /* ---------------- 发票验真（P2-OCR-11） ---------------- */

    /**
     * 确认占用前的验真把关：验真未通过直接拦；尚未验真弹二次确认，
     * 避免"一次不点验真就把票占掉"（自制演示票税局查不到，允许人工确认继续）。
     */
    private void tryConfirmInvoice(long claimId, InvoiceItem inv, Long todoId) {
        if ("FAILED".equals(inv.verifyStatus)) {
            host.toast("这张发票验真未通过，不能确认占用", true);
            return;
        }
        if ("SUCCESS".equals(inv.verifyStatus)) {
            doConfirmOccupied(claimId, inv, todoId);
            return;
        }
        new AlertDialog.Builder(getContext())
                .setTitle("这张发票还没验真")
                .setMessage("票号 " + (inv.invoiceNo == null || inv.invoiceNo.isEmpty() ? "—" : inv.invoiceNo)
                        + "\n\n建议先点「验真」，由税局核验票面真伪后再确认占用。"
                        + "\n自制演示票在税局查不到，可选「仍要占用」继续走流程。")
                .setPositiveButton("仍要占用", (d, w) -> doConfirmOccupied(claimId, inv, todoId))
                .setNegativeButton("去验真", null)
                .show();
    }

    private void doConfirmOccupied(long claimId, InvoiceItem inv, Long todoId) {
        String msg = host.store().confirmInvoice(claimId, inv.id);
        host.toast(msg, false);
        if (todoId != null) openTodo(todoId);
    }

    /** 财务在确认占用前先验真：税局返回一致才算通过，结果回写单据。 */
    private void runVerify(long claimId, InvoiceItem inv, Long todoId, TextView btn) {
        if (!com.example.oareimbursejava.ocr.OcrConfig.ready(getContext())) {
            host.toast("未配置腾讯云密钥，无法验真；可在侧栏「票据识别」里配置", true);
            return;
        }
        if (inv.invoiceNo == null || inv.invoiceNo.trim().isEmpty()) {
            host.toast("这张发票没有票号，无法验真", true);
            return;
        }
        if (inv.issueDate == null || inv.issueDate.trim().isEmpty()) {
            host.toast("这张发票没有开票日期，无法验真", true);
            return;
        }
        btn.setEnabled(false);
        btn.setAlpha(0.5f);
        host.toast("正在向税局查验…", false);
        final Context ctx = getContext();
        final String code = inv.invoiceCode;
        final String number = inv.invoiceNo;
        final String date = inv.issueDate;
        final String check = inv.checkCode;
        final Double pretax = com.example.oareimbursejava.ocr.TencentOcrClient.verifyAmountParam(
                inv.amount, inv.pretaxAmount, inv.typeLabel, inv.isFullElectronic());
        VERIFY_POOL.execute(() -> {
            com.example.oareimbursejava.ocr.TencentOcrClient.VerifyResult r;
            try {
                r = com.example.oareimbursejava.ocr.TencentOcrClient.verifyInvoice(
                        com.example.oareimbursejava.ocr.OcrConfig.secretId(ctx),
                        com.example.oareimbursejava.ocr.OcrConfig.secretKey(ctx),
                        code, number, date, check, pretax);
            } catch (Exception e) {
                r = new com.example.oareimbursejava.ocr.TencentOcrClient.VerifyResult(
                        false, e.getMessage() == null ? "验真失败" : e.getMessage(), "", "");
            }
            final com.example.oareimbursejava.ocr.TencentOcrClient.VerifyResult res = r;
            ui.post(() -> {
                if (!isShown() && getParent() == null) return;
                host.store().markInvoiceVerified(claimId, inv.id, res.pass, res.message);
                host.toast(res.pass ? "验真通过：" + res.message : "验真未通过：" + res.message, !res.pass);
                if (todoId != null) openTodo(todoId);
            });
        });
    }

    /** 导出后给一个「打开」入口：用 FileProvider 授权给系统 PDF 阅读器，不用再去文件管理器里翻。 */
    private void askOpenPdf(File f) {
        new AlertDialog.Builder(getContext())
                .setTitle("PDF 已导出")
                .setMessage(f.getName() + "\n" + f.getAbsolutePath())
                .setPositiveButton("打开", (d, w) -> {
                    try {
                        android.net.Uri uri = androidx.core.content.FileProvider.getUriForFile(
                                getContext(), getContext().getPackageName() + ".fileprovider", f);
                        getContext().startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW)
                                .setDataAndType(uri, "application/pdf")
                                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION));
                    } catch (Exception e) {
                        host.toast("这台设备没有能打开 PDF 的应用", true);
                    }
                })
                .setNegativeButton("知道了", null)
                .show();
    }

    /** 验真状态标签：加「验真：」前缀，避免和旁边的占用状态并排时被读成自相矛盾。 */
    private TextView verifyTag(Context ctx, InvoiceItem inv) {
        if ("SUCCESS".equals(inv.verifyStatus)) return UiKit.tag(ctx, "验真：已通过", "green");
        if ("FAILED".equals(inv.verifyStatus)) return UiKit.tag(ctx, "验真：未通过", "red");
        return UiKit.tag(ctx, "验真：未验真", "gray");
    }

    private void doDecide(long todoId, String action, String comment) {
        AppStore.DecideResult res = host.store().decide(todoId, action, comment);
        host.toast(res.message, !res.ok);
        if (!res.ok) return;
        close();
        host.refreshChrome();
        host.go(host.store().page);
    }

    private TextView sectionTitle(Context ctx, String title) {
        TextView tv = UiKit.text(ctx, title, 12.5f, Models.INK_3, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(ctx, 18);
        lp.bottomMargin = UiKit.dp(ctx, 8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void addKv(LinearLayout parent, Context ctx, String k, String v) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4));
        row.addView(UiKit.text(ctx, k, 12.5f, Models.INK_3, false), new LinearLayout.LayoutParams(UiKit.dp(ctx, 82), LayoutParams.WRAP_CONTENT));
        row.addView(UiKit.text(ctx, v == null ? "" : v, 12.5f, Models.INK, true), new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(row);
    }

    private LinearLayout tableCard(Context ctx) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE, 1f, 9f));
        box.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 4), UiKit.dp(ctx, 10), UiKit.dp(ctx, 4));
        return box;
    }

    private void addSimpleRow(LinearLayout parent, Context ctx, String left, String mid, String right) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8));
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(UiKit.text(ctx, left == null ? "" : left, 12.5f, Models.INK, true));
        if (mid != null && !mid.isEmpty()) col.addView(UiKit.text(ctx, mid, 11.5f, Models.INK_3, false));
        row.addView(col, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        row.addView(UiKit.text(ctx, right == null ? "" : right, 12.5f, Models.INK_2, true));
        parent.addView(row);
    }

    private LinearLayout timelineRow(Context ctx, TimelineNode n, boolean hasLine) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String st = n.state == null ? "TODO" : n.state.toUpperCase();
        int bg = Models.MUTED;
        int fg = Models.INK_3;
        String sym = "";
        if ("DONE".equals(st)) { bg = Models.GREEN; fg = Color.WHITE; sym = "✓"; }
        else if ("ACTIVE".equals(st)) { bg = Models.PRIMARY; fg = Color.WHITE; sym = "●"; }
        else if ("RETURN".equals(st)) { bg = Models.ORANGE; fg = Color.WHITE; sym = "↩"; }
        else if ("REJECT".equals(st)) { bg = Models.RED; fg = Color.WHITE; sym = "×"; }

        LinearLayout left = new LinearLayout(ctx);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView dot = new TextView(ctx);
        dot.setText(sym);
        dot.setTextColor(fg);
        dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        dot.setTypeface(Typeface.DEFAULT_BOLD);
        dot.setGravity(Gravity.CENTER);
        dot.setBackground(UiKit.circleBg(ctx, bg, 0, 0));
        left.addView(dot, new LinearLayout.LayoutParams(UiKit.dp(ctx, 23), UiKit.dp(ctx, 23)));
        if (hasLine) {
            View line = new View(ctx);
            line.setBackgroundColor(Models.LINE_2);
            left.addView(line, new LinearLayout.LayoutParams(UiKit.dp(ctx, 2), UiKit.dp(ctx, 28)));
        }
        row.addView(left);

        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, 0, UiKit.dp(ctx, 12));
        body.addView(UiKit.text(ctx, n.nodeName, 12.5f, Models.INK, true));
        String sub = n.assigneeName + (!n.actedAt.isEmpty() ? " · " + Models.fmtTime(n.actedAt) : ("TODO".equals(st) ? " · 等待中" : ""));
        body.addView(UiKit.text(ctx, sub, 11.5f, Models.INK_3, false));
        if (n.comment != null && !n.comment.isEmpty()) {
            int opBg = "REJECT".equals(st) ? Models.RED_L : "RETURN".equals(st) ? Models.ORANGE_L : Models.MUTED;
            int opFg = "REJECT".equals(st) ? Models.RED : "RETURN".equals(st) ? 0xFF8A6510 : Models.INK_2;
            TextView op = UiKit.text(ctx, n.comment, 12f, opFg, false);
            op.setBackground(UiKit.roundBg(ctx, opBg, 0, 0, 7f));
            op.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 6), UiKit.dp(ctx, 10), UiKit.dp(ctx, 6));
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            olp.topMargin = UiKit.dp(ctx, 4);
            body.addView(op, olp);
        }
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        blp.leftMargin = UiKit.dp(ctx, 11);
        row.addView(body, blp);
        return row;
    }
}
