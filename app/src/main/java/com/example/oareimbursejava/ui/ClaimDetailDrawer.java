package com.example.oareimbursejava.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.example.oareimbursejava.data.AppExecutors;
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
import com.example.oareimbursejava.sign.SignatureCodec;
import com.example.oareimbursejava.sign.SignaturePad;

import java.io.File;

public class ClaimDetailDrawer extends FrameLayout {

    private final Host host;
    private final LinearLayout drawerPanel;
    private Long openClaimId;
    private Long openTodoId;
    private ScrollView detailScroll;
    private EditText opinionEt;
    private SignaturePad approvePad;
    private String pendingApproveSign = "";

    public ClaimDetailDrawer(Context ctx, Host host) {
        super(ctx);
        this.host = host;
        setVisibility(View.GONE);
        setClickable(true);
        setBackgroundColor(Models.BG);

        drawerPanel = new LinearLayout(ctx);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        drawerPanel.setBackgroundColor(Models.BG);
        drawerPanel.setClickable(true);
        addView(drawerPanel, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public boolean isOpen() {
        return getVisibility() == View.VISIBLE;
    }

    public void close() {
        if (getVisibility() != View.VISIBLE) return;
        UiMotion.fadeOut(this, () -> {
            recycleBitmaps(drawerPanel);
            drawerPanel.removeAllViews();
            openClaimId = null;
            openTodoId = null;
        });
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
        boolean stayOpen = isOpen() && openTodoId != null && openTodoId == todoId;
        int scrollY = stayOpen && detailScroll != null ? detailScroll.getScrollY() : 0;
        String opinion = stayOpen && opinionEt != null ? opinionEt.getText().toString() : "";
        pendingApproveSign = stayOpen && approvePad != null && approvePad.hasSignature() ? approvePad.exportPngBase64() : "";
        openTodoId = todoId;
        openClaimId = row.id;
        render(host.store().buildDetail(row), todoId);
        pendingApproveSign = "";
        if (stayOpen) {
            if (opinionEt != null && !opinion.isEmpty()) opinionEt.setText(opinion);
            if (detailScroll != null) detailScroll.post(() -> detailScroll.scrollTo(0, scrollY));
        } else {
            reveal();
        }
    }

    private void reveal() {
        setVisibility(View.VISIBLE);
        UiMotion.fadeIn(this);
    }

    private void render(ClaimDetail d, Long todoId) {
        Context ctx = getContext();
        AppStore st = host.store();
        recycleBitmaps(drawerPanel);
        drawerPanel.removeAllViews();
        detailScroll = null;
        opinionEt = null;
        approvePad = null;

        ClaimRow form = d.form;
        boolean isApply = "TRAVEL_APPLY".equals(form.claimType);
        boolean isClaim = !isApply;
        Models.StatusInfo statusInfo = Models.statusOf(form.status);
        ClaimTypeInfo typeInfo = Models.TYPES.get(form.claimType);
        boolean canDecide = todoId != null;
        boolean isFinNode = "FINANCE".equals(form.currentNode) && st.user != null && st.user.isFinance() && isClaim;

        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackgroundColor(Models.CARD);
        head.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 12), UiKit.dp(ctx, 16), UiKit.dp(ctx, 12));

        ImageView backBtn = IconFactory.iconView(ctx, "back", 20, Models.INK_2);
        backBtn.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 10), UiKit.dp(ctx, 10), UiKit.dp(ctx, 10));
        backBtn.setClickable(true);
        backBtn.setFocusable(true);
        backBtn.setContentDescription("返回");
        backBtn.setOnClickListener(v -> close());
        head.addView(backBtn, new LinearLayout.LayoutParams(UiKit.dp(ctx, 40), UiKit.dp(ctx, 40)));

        LinearLayout hl = new LinearLayout(ctx);
        hl.setOrientation(LinearLayout.VERTICAL);
        hl.addView(UiKit.text(ctx, form.reason.isEmpty() ? form.claimNo : form.reason, 15.5f, Models.INK, true));
        String subStr = form.claimNo + " · " + (typeInfo != null ? typeInfo.label : form.typeLabel) + (todoId != null ? " · 待您审批" : "");
        TextView subTv = UiKit.text(ctx, subStr, 12f, Models.INK_3, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp.topMargin = UiKit.dp(ctx, 3);
        hl.addView(subTv, slp);
        LinearLayout.LayoutParams hllp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        hllp.leftMargin = UiKit.dp(ctx, 4);
        head.addView(hl, hllp);
        drawerPanel.addView(head);
        drawerPanel.addView(UiKit.divider(ctx));

        ScrollView sv = new ScrollView(ctx);
        detailScroll = sv;
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 16), UiKit.dp(ctx, 18), UiKit.dp(ctx, 20));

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

        body.addView(sectionTitle(ctx, "基本信息"));
        addKv(body, ctx, "单号", form.claimNo);
        addKv(body, ctx, "申请人", d.applicantName);
        addKv(body, ctx, "状态", statusInfo.label);
        addKv(body, ctx, "提交时间", Models.fmtTime(form.createdAt));
        addSignaturePreview(body, ctx, "申请人签名", d.applicantSignature);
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
                    if ("FAILED".equals(inv.verifyStatus) && inv.verifyMessage != null && !inv.verifyMessage.isEmpty()) {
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

        body.addView(sectionTitle(ctx, "审批链路"));
        for (int i = 0; i < d.timeline.size(); i++) {
            TimelineNode n = d.timeline.get(i);
            body.addView(timelineRow(ctx, n, i < d.timeline.size() - 1));
        }

        if (canDecide) {
            body.addView(sectionTitle(ctx, "审批签名"));
            TextView signTip = UiKit.text(ctx, "确认通过前，请完成本次审批签名。可手写，也可添加已保存签名。", 12f, Models.INK_3, false);
            body.addView(signTip);
            String signUser = host.store().user != null ? host.store().user.username : "";
            approvePad = new SignaturePad(ctx, pendingApproveSign, signUser);
            LinearLayout.LayoutParams padLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            padLp.topMargin = UiKit.dp(ctx, 8);
            body.addView(approvePad, padLp);
        }

        sv.addView(body);
        drawerPanel.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        drawerPanel.addView(UiKit.divider(ctx));
        if (canDecide) {
            LinearLayout opBox = new LinearLayout(ctx);
            opBox.setOrientation(LinearLayout.VERTICAL);
            opBox.setBackgroundColor(Models.SUBTLE);
            opBox.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 12), UiKit.dp(ctx, 16), UiKit.dp(ctx, 14));

            opinionEt = new EditText(ctx);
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
            pass.setOnClickListener(v -> doDecide(todoId, "pass", opinionEt.getText().toString(),
                    approvePad != null && approvePad.hasSignature() ? approvePad.exportPngBase64() : ""));
            btns.addView(pass, plp);
            opBox.addView(btns, blp);

            if (isFinNode) {
                TextView finTip = UiKit.text(ctx, "财务节点通过前，必须逐张确认上方发票已占用", 11.5f, Models.ORANGE, false);
                LinearLayout.LayoutParams ftlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                ftlp.topMargin = UiKit.dp(ctx, 6);
                opBox.addView(finTip, ftlp);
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
                pdfBtn.setEnabled(false);
                host.toast("正在导出 PDF…", false);
                final long claimId = form.id;
                AppExecutors.io(() -> {
                    try {
                        File f = host.store().exportClaimPdf(claimId);
                        AppExecutors.main(() -> {
                            pdfBtn.setEnabled(true);
                            host.toast("PDF 已导出\n" + f.getAbsolutePath(), false);
                        });
                    } catch (Exception e) {
                        String msg = e.getMessage() == null ? "导出失败" : e.getMessage();
                        AppExecutors.main(() -> {
                            pdfBtn.setEnabled(true);
                            host.toast("导出失败：" + msg, true);
                        });
                    }
                });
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
        AppExecutors.io(() -> {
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
            AppExecutors.main(() -> {
                if (!isShown() && getParent() == null) return;
                host.store().markInvoiceVerified(claimId, inv.id, res.pass, res.message);
                host.toast(res.pass ? "验真通过：" + res.message : "验真未通过：" + res.message, !res.pass);
                if (todoId != null) openTodo(todoId);
            });
        });
    }

    private TextView verifyTag(Context ctx, InvoiceItem inv) {
        if ("SUCCESS".equals(inv.verifyStatus)) return UiKit.tag(ctx, "验真：已通过", "green");
        if ("FAILED".equals(inv.verifyStatus)) return UiKit.tag(ctx, "验真：未通过", "red");
        return UiKit.tag(ctx, "验真：未验真", "gray");
    }

    private void doDecide(long todoId, String action, String comment) {
        doDecide(todoId, action, comment, "");
    }

    private void doDecide(long todoId, String action, String comment, String signaturePng) {
        AppStore.DecideResult res = host.store().decide(todoId, action, comment, signaturePng);
        host.toast(res.message, !res.ok);
        if (!res.ok) return;
        close();
        host.refreshChrome();
        host.go(host.store().page);
    }

    private void addSignaturePreview(LinearLayout parent, Context ctx, String title, String image) {
        parent.addView(sectionTitle(ctx, title));
        ImageView view = signatureImage(ctx, image, 96);
        if (view == null) {
            parent.addView(UiKit.text(ctx, "尚未留存签名", 12.5f, Models.INK_3, false));
            return;
        }
        parent.addView(view, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, UiKit.dp(ctx, 96)));
    }

    private ImageView signatureImage(Context ctx, String image, int heightDp) {
        ImageView view = new ImageView(ctx);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE, 1f, 8f));
        view.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 6), UiKit.dp(ctx, 8), UiKit.dp(ctx, 6));
        Bitmap bitmap = SignatureCodec.fromBase64(image);
        if (bitmap == null) return null;
        view.setImageBitmap(bitmap);
        view.setContentDescription("签名");
        return view;
    }

    private void recycleBitmaps(View root) {
        if (root instanceof ImageView) {
            ImageView image = (ImageView) root;
            Drawable drawable = image.getDrawable();
            image.setImageDrawable(null);
            if (drawable instanceof BitmapDrawable) {
                Bitmap bitmap = ((BitmapDrawable) drawable).getBitmap();
                if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
            }
            return;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) recycleBitmaps(group.getChildAt(i));
        }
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
        ImageView sign = signatureImage(body.getContext(), n.signatureImage, 72);
        if (sign != null) {
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, UiKit.dp(body.getContext(), 72));
            slp.topMargin = UiKit.dp(body.getContext(), 6);
            body.addView(sign, slp);
        }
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
