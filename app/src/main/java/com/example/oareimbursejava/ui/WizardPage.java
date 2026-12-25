package com.example.oareimbursejava.ui;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.example.oareimbursejava.data.AppStore;
import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.model.Models.ChainPreviewNode;
import com.example.oareimbursejava.model.Models.ClaimDetail;
import com.example.oareimbursejava.model.Models.ClaimRow;
import com.example.oareimbursejava.model.Models.ClaimTypeInfo;
import com.example.oareimbursejava.model.Models.DictItem;
import com.example.oareimbursejava.model.Models.ExpenseItem;
import com.example.oareimbursejava.model.Models.InvoiceItem;
import com.example.oareimbursejava.model.Models.LegItem;
import com.example.oareimbursejava.model.Models.PersonItem;
import com.example.oareimbursejava.model.Models.ProjectItem;
import com.example.oareimbursejava.model.Models.TravelApplyBrief;
import com.example.oareimbursejava.ocr.InvoiceDraft;
import com.example.oareimbursejava.ocr.InvoiceOcrService;
import com.example.oareimbursejava.ocr.InvoiceQrParser;
import com.example.oareimbursejava.ocr.OcrConfig;
import com.example.oareimbursejava.ocr.TencentOcrClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 1:1 复刻 index.html [data-page="create"] 与 app.js W 分步向导（含表单校验、Luhn、联动日期、事由自动关联、JSON 导入导出）。
 */
public class WizardPage extends LinearLayout {

    private final Host host;
    private final LinearLayout stepperBox;
    private final LinearLayout stepContainer;

    private String type;
    private int step = 1;
    private Long editClaimId;

    // 表单缓存状态（返回上一步不丢失）
    private String reason = "";
    private Long projectId;
    private String dateStart = "";
    private String dateEnd = "";
    private String remark2 = "";
    private Long sourceApplyId;
    private String payeeBank = "";
    private String payeeAccount = "";
    private boolean payeeReusedBanner = false;

    private final List<PersonItem> persons = new ArrayList<>();
    private final List<LegItem> legs = new ArrayList<>();
    private final List<ExpenseItem> expenses = new ArrayList<>();
    private final List<InvoiceItem> invoices = new ArrayList<>();

    // 当前步骤关键控件引用（用于校验标红）
    private EditText etReason;
    private TextView errReason;
    private Spinner spProject;
    private TextView errProject;
    private TextView tvDateStart, errDateStart;
    private TextView tvDateEnd, errDateEnd;
    private Spinner spSourceApply;
    private TextView errSourceApply;
    private Spinner spBank;
    private TextView errBank;
    private EditText etAccount;
    private TextView errAccount;
    private EditText etRemark;
    private LinearLayout personRowsBox, legRowsBox, expenseRowsBox, invRowsBox;
    private TextView tvTotalAmount, errInvZone, errExpZone;

    /** 识别任务串行执行，避免并发调用腾讯云触发 QPS 限流（P3-OCR-18）。 */
    private static final java.util.concurrent.ExecutorService OCR_POOL =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    public WizardPage(Context ctx, Host host) {
        super(ctx);
        this.host = host;
        setOrientation(LinearLayout.VERTICAL);

        addView(UiKit.serifHeading(ctx, "发起报销", 21f));
        TextView sub = UiKit.text(ctx, "按流程分步填写，信息自动保存草稿，随时可退出继续", 12.5f, Models.INK_3, false);
        LayoutParams slp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp.topMargin = UiKit.dp(ctx, 3);
        slp.bottomMargin = UiKit.dp(ctx, 14);
        addView(sub, slp);

        stepperBox = new LinearLayout(ctx);
        stepperBox.setOrientation(LinearLayout.HORIZONTAL);
        stepperBox.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams stLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        stLp.bottomMargin = UiKit.dp(ctx, 16);
        addView(stepperBox, stLp);

        stepContainer = new LinearLayout(ctx);
        stepContainer.setOrientation(LinearLayout.VERTICAL);
        addView(stepContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    /**
     * 点输入框以外的空白处：让 EditText 失焦并收起软键盘。
     * 之前点空白没反应，键盘会一直挂在底部把「下一步」压住。
     */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        if (ev.getAction() == android.view.MotionEvent.ACTION_DOWN) {
            View focus = findFocus();
            if (focus instanceof EditText) {
                android.graphics.Rect r = new android.graphics.Rect();
                focus.getGlobalVisibleRect(r);
                if (!r.contains((int) ev.getRawX(), (int) ev.getRawY())) {
                    focus.clearFocus();
                    hideIme();
                }
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void hideIme() {
        try {
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager)
                    getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(getWindowToken(), 0);
        } catch (Throwable ignore) {
        }
    }

    public void start(String initialType, Long editId) {
        reset();
        this.type = initialType;
        this.editClaimId = editId;
        if (editId != null) {
            loadDraft(editId);
            gotoStep(2);
        } else {
            if ("TRAVEL_APPLY".equals(type) && dateStart.isEmpty()) {
                dateStart = Models.todayStr();
                dateEnd = dateStart;
            }
            gotoStep(1);
        }
    }

    private void reset() {
        type = null;
        step = 1;
        editClaimId = null;
        reason = "";
        projectId = null;
        dateStart = "";
        dateEnd = "";
        remark2 = "";
        sourceApplyId = null;
        payeeBank = "";
        payeeAccount = "";
        payeeReusedBanner = false;
        persons.clear();
        legs.clear();
        expenses.clear();
        invoices.clear();
    }

    private void loadDraft(long id) {
        AppStore st = host.store();
        ClaimRow row = st.findClaimById(id);
        if (row == null) return;
        ClaimDetail d = st.buildDetail(row);
        this.type = row.claimType;
        this.reason = row.reason != null ? row.reason : "";
        if ("TRAVEL_APPLY".equals(type)) {
            this.projectId = d.projectId != null ? d.projectId : 1L;
            this.dateStart = d.startDate;
            this.dateEnd = d.endDate;
            this.remark2 = d.remark;
            persons.clear();
            persons.addAll(d.persons);
            legs.clear();
            legs.addAll(d.legs);
        } else {
            this.sourceApplyId = d.sourceApplyId != null ? d.sourceApplyId : 301L;
            this.payeeBank = d.payeeBank;
            this.payeeAccount = d.payeeAccount != null && !d.payeeAccount.isEmpty() ? d.payeeAccount : "";
            expenses.clear();
            expenses.addAll(d.expenses);
            invoices.clear();
            invoices.addAll(d.invoices);
        }
    }

    private void gotoStep(int s) {
        this.step = s;
        renderStepper();
        stepContainer.removeAllViews();
        if (s == 1) renderStep1();
        else if (s == 2) renderStep2();
        else if (s == 3) renderStep3();
        else renderStep4();
    }

    private void renderStepper() {
        Context ctx = getContext();
        stepperBox.removeAllViews();
        String[] labels = {"选择类型", "填写信息", "票据·OCR", "确认提交"};
        for (int i = 0; i < labels.length; i++) {
            int s = i + 1;
            boolean active = s == step;
            boolean done = s < step;

            LinearLayout col = new LinearLayout(ctx);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);

            TextView num = new TextView(ctx);
            num.setText(done ? "✓" : String.valueOf(s));
            num.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            num.setTypeface(Typeface.DEFAULT_BOLD);
            num.setGravity(Gravity.CENTER);
            int bg = active ? Models.PRIMARY : done ? Models.GREEN : Models.CARD;
            int stroke = active ? Models.PRIMARY : done ? Models.GREEN : Models.LINE_2;
            num.setTextColor((active || done) ? Color.WHITE : Models.INK_3);
            num.setBackground(UiKit.circleBg(ctx, bg, stroke, 1.5f));
            col.addView(num, new LayoutParams(UiKit.dp(ctx, 26), UiKit.dp(ctx, 26)));

            TextView lab = UiKit.text(ctx, labels[i], 11f, active ? Models.PRIMARY : done ? Models.GREEN : Models.INK_3, active);
            LayoutParams llp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            llp.topMargin = UiKit.dp(ctx, 4);
            col.addView(lab, llp);

            stepperBox.addView(col, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            if (i < labels.length - 1) {
                View line = new View(ctx);
                line.setBackgroundColor(s < step ? Models.GREEN : Models.LINE_2);
                LayoutParams lnp = new LayoutParams(0, UiKit.dp(ctx, 2), 1f);
                lnp.bottomMargin = UiKit.dp(ctx, 16);
                lnp.leftMargin = UiKit.dp(ctx, 4);
                lnp.rightMargin = UiKit.dp(ctx, 4);
                stepperBox.addView(line, lnp);
            }
        }
    }

    /* ---------------- 步骤 1：选择类型 ---------------- */
    private void renderStep1() {
        Context ctx = getContext();
        String idt = host.store().user != null ? host.store().user.identity : "teacher";
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);

        final TextView nextBtn = UiKit.btnPrimary(ctx, "下一步", false);
        UiKit.setBtnPrimaryEnabled(ctx, nextBtn, type != null, false);

        int idx = 0;
        for (ClaimTypeInfo t : Models.TYPES.values()) {
            boolean sel = t.code.equals(type);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(UiKit.roundBg(ctx, sel ? 0xFFF7FAF7 : Models.CARD, sel ? Models.PRIMARY : Models.LINE, sel ? 1.5f : 1f, 10f));
            card.setPadding(UiKit.dp(ctx, 15), UiKit.dp(ctx, 15), UiKit.dp(ctx, 15), UiKit.dp(ctx, 15));
            card.setClickable(true);
            card.setOnClickListener(v -> {
                type = t.code;
                if ("TRAVEL_APPLY".equals(type) && dateStart.isEmpty()) {
                    dateStart = Models.todayStr();
                    dateEnd = dateStart;
                }
                // 必须整体重绘：只调 renderStep1 会往 stepContainer 里再叠一份列表
                gotoStep(1);
            });

            card.addView(UiKit.iconBadge(ctx, t.icon, t.color, 44, 21));

            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            body.addView(UiKit.text(ctx, t.label, 14.5f, Models.INK, true));
            TextView desc = UiKit.text(ctx, t.desc, 12f, Models.INK_2, false);
            LayoutParams dlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            dlp.topMargin = UiKit.dp(ctx, 3);
            body.addView(desc, dlp);
            TextView ch = UiKit.text(ctx, "链路：" + t.chainFor(idt), 11.5f, Models.INK_3, false);
            LayoutParams clp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            clp.topMargin = UiKit.dp(ctx, 5);
            body.addView(ch, clp);

            LayoutParams blp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            blp.leftMargin = UiKit.dp(ctx, 12);
            blp.rightMargin = UiKit.dp(ctx, 10);
            card.addView(body, blp);

            TextView radio = new TextView(ctx);
            radio.setText(sel ? "✓" : "");
            radio.setTextColor(Color.WHITE);
            radio.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            radio.setGravity(Gravity.CENTER);
            radio.setBackground(UiKit.circleBg(ctx, sel ? Models.PRIMARY : Color.TRANSPARENT, sel ? Models.PRIMARY : Models.LINE_2, 1.5f));
            card.addView(radio, new LayoutParams(UiKit.dp(ctx, 20), UiKit.dp(ctx, 20)));

            LayoutParams cardLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (idx++ > 0) cardLp.topMargin = UiKit.dp(ctx, 10);
            list.addView(card, cardLp);
        }
        stepContainer.addView(list);

        LinearLayout foot = stepFooter(ctx);
        TextView cancel = UiKit.btnGhost(ctx, "取消", false);
        cancel.setOnClickListener(v -> host.go("dashboard"));
        foot.addView(cancel);
        nextBtn.setOnClickListener(v -> {
            if (type == null) return;
            gotoStep(2);
        });
        LayoutParams nlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        nlp.leftMargin = UiKit.dp(ctx, 10);
        foot.addView(nextBtn, nlp);
        stepContainer.addView(foot);
    }

    /* ---------------- 步骤 2：基本信息 + 动态区 ---------------- */
    private void renderStep2() {
        Context ctx = getContext();
        AppStore st = host.store();
        boolean isApply = "TRAVEL_APPLY".equals(type);

        // 自动绑卡带出
        if (!isApply && editClaimId == null && payeeBank.isEmpty() && payeeAccount.isEmpty()) {
            String[] saved = st.loadPayee();
            if (saved != null) {
                if (Models.BANKS.contains(saved[0])) payeeBank = saved[0];
                if (saved[1] != null && saved[1].matches("^\\d{19}$")) payeeAccount = saved[1];
                payeeReusedBanner = !payeeBank.isEmpty() || !payeeAccount.isEmpty();
            }
        }

        // 基本信息卡片
        LinearLayout baseCard = UiKit.panel(ctx);
        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(UiKit.text(ctx, "基本信息", 15f, Models.INK, true), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView btnExp = UiKit.btnGhost(ctx, "⬇ 导出", true);
        btnExp.setOnClickListener(v -> exportFormJson());
        head.addView(btnExp);

        TextView btnImp = UiKit.btnGhost(ctx, "⬆ 导入", true);
        LayoutParams impLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        impLp.leftMargin = UiKit.dp(ctx, 8);
        btnImp.setOnClickListener(v -> host.requestPickFile("application/json", (uri, name) -> importFormJson(uri)));
        head.addView(btnImp, impLp);
        baseCard.addView(head);

        // 事由
        baseCard.addView(fieldTitle(ctx, "报销事由", true));
        etReason = formInput(ctx, "例如：赴杭州参加全国大学生电子设计竞赛", reason);
        errReason = errorView(ctx);
        etReason.addTextChangedListener(new SimpleWatcher(s -> {
            reason = s;
            clearErr(etReason, errReason);
            autoMatchApply();
        }));
        baseCard.addView(etReason);
        baseCard.addView(errReason);

        // 申请部门 / 申请人（只读）
        LinearLayout roRow = new LinearLayout(ctx);
        roRow.setOrientation(LinearLayout.HORIZONTAL);
        LayoutParams roLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        roLp.topMargin = UiKit.dp(ctx, 10);
        LinearLayout c1 = new LinearLayout(ctx); c1.setOrientation(LinearLayout.VERTICAL);
        c1.addView(fieldTitle(ctx, "申请部门 / 学院", false));
        c1.addView(readonlyField(ctx, st.user != null ? st.user.deptName : "电子信息学院"));
        roRow.addView(c1, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout c2 = new LinearLayout(ctx); c2.setOrientation(LinearLayout.VERTICAL);
        c2.addView(fieldTitle(ctx, "申请人", false));
        c2.addView(readonlyField(ctx, st.user != null ? st.user.realName : "张同学"));
        LayoutParams c2Lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        c2Lp.leftMargin = UiKit.dp(ctx, 10);
        roRow.addView(c2, c2Lp);
        baseCard.addView(roRow, roLp);

        if (isApply) {
            if (dateStart.isEmpty()) dateStart = Models.todayStr();
            if (dateEnd.isEmpty() || dateEnd.compareTo(dateStart) < 0) dateEnd = dateStart;

            baseCard.addView(fieldTitle(ctx, "关联项目 / 预算编号", true));
            List<String> projNames = new ArrayList<>();
            projNames.add("请选择项目（必填）");
            int selIdx = 0;
            for (int i = 0; i < st.projects.size(); i++) {
                ProjectItem p = st.projects.get(i);
                projNames.add(p.code + " · " + p.name);
                if (projectId != null && projectId == p.id) selIdx = i + 1;
            }
            spProject = styledSpinner(ctx, projNames, selIdx);
            errProject = errorView(ctx);
            spProject.setOnItemSelectedListener(new SimpleSelect(pos -> {
                projectId = pos == 0 ? null : st.projects.get(pos - 1).id;
                clearErr(spProject, errProject);
            }));
            baseCard.addView(spProject);
            baseCard.addView(errProject);

            LinearLayout dateRow = new LinearLayout(ctx);
            dateRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout dc1 = new LinearLayout(ctx); dc1.setOrientation(LinearLayout.VERTICAL);
            dc1.addView(fieldTitle(ctx, "开始日期", true));
            tvDateStart = datePickerField(ctx, dateStart, null, d -> {
                dateStart = d;
                tvDateStart.setText(d);
                if (dateEnd.isEmpty() || dateEnd.compareTo(dateStart) < 0) {
                    dateEnd = dateStart;
                    tvDateEnd.setText(dateEnd);
                }
                clearErr(tvDateStart, errDateStart);
            });
            errDateStart = errorView(ctx);
            dc1.addView(tvDateStart);
            dc1.addView(errDateStart);
            dateRow.addView(dc1, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout dc2 = new LinearLayout(ctx); dc2.setOrientation(LinearLayout.VERTICAL);
            dc2.addView(fieldTitle(ctx, "结束日期", true));
            tvDateEnd = datePickerField(ctx, dateEnd, null, d -> {
                if (!dateStart.isEmpty() && d.compareTo(dateStart) < 0) {
                    host.toast("结束日期不能早于开始日期，已自动调整", true);
                    d = dateStart;
                }
                dateEnd = d;
                tvDateEnd.setText(d);
                clearErr(tvDateEnd, errDateEnd);
            });
            errDateEnd = errorView(ctx);
            dc2.addView(tvDateEnd);
            dc2.addView(errDateEnd);
            LayoutParams dc2Lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            dc2Lp.leftMargin = UiKit.dp(ctx, 10);
            dateRow.addView(dc2, dc2Lp);
            baseCard.addView(dateRow);
        }
        stepContainer.addView(baseCard);

        // 动态区卡片
        LinearLayout extraCard = UiKit.panel(ctx);
        LayoutParams exLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        exLp.topMargin = UiKit.dp(ctx, 14);
        if (isApply) {
            if (persons.isEmpty()) persons.add(new PersonItem(st.user != null ? st.user.id : null, "", "STAFF", false));
            if (legs.isEmpty()) legs.add(new LegItem("", "", "HIGH_RAIL", ""));

            extraCard.addView(sectionHeaderWithTag(ctx, "出差人", "至少一人", "blue"));
            personRowsBox = new LinearLayout(ctx);
            personRowsBox.setOrientation(LinearLayout.VERTICAL);
            extraCard.addView(personRowsBox);
            TextView addP = UiKit.text(ctx, "＋ 添加出差人", 13f, Models.PRIMARY, true);
            addP.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 6));
            addP.setClickable(true);
            addP.setOnClickListener(v -> {
                persons.add(new PersonItem(null, "", "", false));
                renderPersonRows();
            });
            extraCard.addView(addP);
            renderPersonRows();

            View sep = UiKit.divider(ctx);
            LayoutParams sepLp = new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, UiKit.dp(ctx, 1)));
            sepLp.topMargin = UiKit.dp(ctx, 10);
            sepLp.bottomMargin = UiKit.dp(ctx, 12);
            extraCard.addView(sep, sepLp);

            extraCard.addView(sectionHeaderWithTag(ctx, "行程安排", "至少一段", "blue"));
            legRowsBox = new LinearLayout(ctx);
            legRowsBox.setOrientation(LinearLayout.VERTICAL);
            extraCard.addView(legRowsBox);
            TextView addL = UiKit.text(ctx, "＋ 添加行程", 13f, Models.PRIMARY, true);
            addL.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 6));
            addL.setClickable(true);
            addL.setOnClickListener(v -> {
                legs.add(new LegItem("", "", "", ""));
                renderLegRows();
            });
            extraCard.addView(addL);
            renderLegRows();

            extraCard.addView(fieldTitle(ctx, "备注（可选）", false));
            etRemark = formInput(ctx, "其他需要说明的事项", remark2);
            etRemark.setSingleLine(false);
            etRemark.setMinLines(2);
            etRemark.addTextChangedListener(new SimpleWatcher(s -> remark2 = s));
            extraCard.addView(etRemark);
        } else {
            List<TravelApplyBrief> applies = st.getApprovedApplies();
            extraCard.addView(fieldTitle(ctx, "关联出差申请（仅已通过可选）", true));
            List<String> appLabels = new ArrayList<>();
            appLabels.add("请选择已通过的出差申请（必填）");
            int appSel = 0;
            for (int i = 0; i < applies.size(); i++) {
                TravelApplyBrief a = applies.get(i);
                appLabels.add(a.claimNo + " · " + a.reason);
                if (sourceApplyId != null && sourceApplyId == a.id) appSel = i + 1;
            }
            spSourceApply = styledSpinner(ctx, appLabels, appSel);
            errSourceApply = errorView(ctx);
            spSourceApply.setOnItemSelectedListener(new SimpleSelect(pos -> {
                sourceApplyId = pos == 0 ? null : applies.get(pos - 1).id;
                clearErr(spSourceApply, errSourceApply);
            }));
            extraCard.addView(spSourceApply);
            extraCard.addView(errSourceApply);

            if (payeeReusedBanner) {
                TextView reuse = UiKit.text(ctx, "已自动填入您上次使用的收款银行与卡号，可修改", 12f, Models.PRIMARY, false);
                reuse.setBackground(UiKit.roundBg(ctx, 0xFFEFF5F1, 0xFFCFE0D7, 1f, 8f));
                reuse.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 8), UiKit.dp(ctx, 12), UiKit.dp(ctx, 8));
                LayoutParams rlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rlp.topMargin = UiKit.dp(ctx, 10);
                extraCard.addView(reuse, rlp);
            }

            extraCard.addView(fieldTitle(ctx, "收款银行", true));
            int bankIdx = Math.max(0, Models.BANKS.indexOf(payeeBank));
            spBank = styledSpinner(ctx, Models.BANKS, bankIdx);
            errBank = errorView(ctx);
            spBank.setOnItemSelectedListener(new SimpleSelect(pos -> {
                payeeBank = pos == 0 ? "" : Models.BANKS.get(pos);
                clearErr(spBank, errBank);
            }));
            extraCard.addView(spBank);
            extraCard.addView(errBank);

            // 收款账号 + 填入演示卡号
            LinearLayout accHead = new LinearLayout(ctx);
            accHead.setOrientation(LinearLayout.HORIZONTAL);
            accHead.setGravity(Gravity.CENTER_VERTICAL);
            LayoutParams ahLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            ahLp.topMargin = UiKit.dp(ctx, 12);
            ahLp.bottomMargin = UiKit.dp(ctx, 6);
            accHead.addView(UiKit.text(ctx, "收款账号（本人银行卡号，19 位） *", 12.5f, Models.INK_2, true));
            TextView demoCardLink = UiKit.text(ctx, "填入演示卡号", 12f, Models.PRIMARY, false);
            demoCardLink.setPaintFlags(demoCardLink.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
            demoCardLink.setClickable(true);
            LayoutParams dclLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            dclLp.leftMargin = UiKit.dp(ctx, 8);
            demoCardLink.setOnClickListener(v -> {
                etAccount.setText("6222020200112233446");
                host.toast("已填入演示卡号，可直接继续流程（正式使用请填本人卡号）", false);
            });
            accHead.addView(demoCardLink, dclLp);
            extraCard.addView(accHead, ahLp);

            etAccount = formInput(ctx, "请输入 19 位银行卡号", payeeAccount);
            etAccount.setInputType(InputType.TYPE_CLASS_NUMBER);
            etAccount.setFilters(new InputFilter[]{new InputFilter.LengthFilter(19)});
            errAccount = errorView(ctx);
            etAccount.addTextChangedListener(new SimpleWatcher(s -> {
                String digits = s.replaceAll("\\D", "");
                if (!digits.equals(s)) {
                    etAccount.setText(digits);
                    etAccount.setSelection(digits.length());
                    return;
                }
                payeeAccount = digits;
                clearErr(etAccount, errAccount);
            }));
            extraCard.addView(etAccount);
            extraCard.addView(errAccount);
        }
        stepContainer.addView(extraCard, exLp);

        LinearLayout foot = stepFooter(ctx);
        TextView prev = UiKit.btnGhost(ctx, "上一步", false);
        prev.setOnClickListener(v -> gotoStep(1));
        foot.addView(prev);
        TextView next = UiKit.btnPrimary(ctx, "下一步", false);
        LayoutParams nlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        nlp.leftMargin = UiKit.dp(ctx, 10);
        next.setOnClickListener(v -> {
            List<String> errs = validateStep2();
            if (!errs.isEmpty()) {
                host.toast("请完善以下必填项：" + joinUnique(errs), true);
                return;
            }
            gotoStep(3);
        });
        foot.addView(next, nlp);
        stepContainer.addView(foot);
    }

    private void renderPersonRows() {
        Context ctx = getContext();
        personRowsBox.removeAllViews();
        List<DictItem> pts = host.store().dicts.get("PERSON_TYPE");
        List<String> ptLabels = new ArrayList<>();
        ptLabels.add("请选择");
        for (DictItem d : pts) ptLabels.add(d.dictLabel);

        for (int i = 0; i < persons.size(); i++) {
            final int idx = i;
            PersonItem p = persons.get(i);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE, 1f, 8f));
            card.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 10), UiKit.dp(ctx, 10), UiKit.dp(ctx, 10));

            LinearLayout row1 = new LinearLayout(ctx);
            row1.setOrientation(LinearLayout.HORIZONTAL);
            row1.setGravity(Gravity.CENTER_VERTICAL);
            int sel = 0;
            for (int k = 0; k < pts.size(); k++) {
                if (pts.get(k).dictCode.equals(p.personType) || pts.get(k).dictLabel.equals(p.personType)) {
                    sel = k + 1; break;
                }
            }
            Spinner sp = styledSpinner(ctx, ptLabels, sel);
            sp.setOnItemSelectedListener(new SimpleSelect(pos -> p.personType = pos == 0 ? "" : pts.get(pos - 1).dictCode));
            row1.addView(sp, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            EditText nameEt = formInput(ctx, "姓名", p.isApplicant && host.store().user != null ? host.store().user.realName : p.guestName);
            nameEt.setEnabled(!p.isApplicant);
            nameEt.addTextChangedListener(new SimpleWatcher(s -> p.guestName = s));
            LayoutParams nLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            nLp.leftMargin = UiKit.dp(ctx, 8);
            row1.addView(nameEt, nLp);
            card.addView(row1);

            LinearLayout row2 = new LinearLayout(ctx);
            row2.setOrientation(LinearLayout.HORIZONTAL);
            row2.setGravity(Gravity.CENTER_VERTICAL);
            LayoutParams r2Lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            r2Lp.topMargin = UiKit.dp(ctx, 6);
            CheckBox cb = new CheckBox(ctx);
            cb.setText("本人");
            cb.setChecked(p.isApplicant);
            cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            cb.setTextColor(Models.INK_2);
            cb.setOnCheckedChangeListener((b, checked) -> {
                p.isApplicant = checked;
                if (checked && host.store().user != null) {
                    p.userId = host.store().user.id;
                    p.guestName = host.store().user.realName;
                    nameEt.setText(host.store().user.realName);
                    nameEt.setEnabled(false);
                } else {
                    p.userId = null;
                    p.guestName = "";
                    nameEt.setText("");
                    nameEt.setEnabled(true);
                }
            });
            row2.addView(cb, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            if (persons.size() > 1) {
                TextView del = UiKit.btnGhost(ctx, "删除", true, Models.RED, 0xFFE8C4BE);
                del.setOnClickListener(v -> {
                    persons.remove(idx);
                    renderPersonRows();
                });
                row2.addView(del);
            }
            card.addView(row2, r2Lp);

            LayoutParams clp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) clp.topMargin = UiKit.dp(ctx, 8);
            personRowsBox.addView(card, clp);
        }
    }

    private void renderLegRows() {
        Context ctx = getContext();
        legRowsBox.removeAllViews();
        List<DictItem> trs = host.store().dicts.get("TRANSPORT");
        List<String> trLabels = new ArrayList<>();
        trLabels.add("交通工具");
        for (DictItem d : trs) trLabels.add(d.dictLabel);

        for (int i = 0; i < legs.size(); i++) {
            final int idx = i;
            LegItem l = legs.get(i);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE, 1f, 8f));
            card.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 10), UiKit.dp(ctx, 10), UiKit.dp(ctx, 10));

            LinearLayout r1 = new LinearLayout(ctx);
            r1.setOrientation(LinearLayout.HORIZONTAL);
            EditText fromEt = formInput(ctx, "出发地（如：湖州）", l.fromPlace);
            fromEt.addTextChangedListener(new SimpleWatcher(s -> l.fromPlace = s));
            r1.addView(fromEt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            EditText toEt = formInput(ctx, "到达地（如：杭州）", l.toPlace);
            toEt.addTextChangedListener(new SimpleWatcher(s -> l.toPlace = s));
            LayoutParams tLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            tLp.leftMargin = UiKit.dp(ctx, 8);
            r1.addView(toEt, tLp);
            card.addView(r1);

            LinearLayout r2 = new LinearLayout(ctx);
            r2.setOrientation(LinearLayout.HORIZONTAL);
            r2.setGravity(Gravity.CENTER_VERTICAL);
            LayoutParams r2Lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            r2Lp.topMargin = UiKit.dp(ctx, 8);

            int sel = 0;
            for (int k = 0; k < trs.size(); k++) {
                if (trs.get(k).dictCode.equals(l.transportCode) || trs.get(k).dictLabel.equals(l.transportCode)) {
                    sel = k + 1; break;
                }
            }
            Spinner sp = styledSpinner(ctx, trLabels, sel);
            sp.setOnItemSelectedListener(new SimpleSelect(pos -> l.transportCode = pos == 0 ? "" : trs.get(pos - 1).dictCode));
            r2.addView(sp, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            TextView dateTv = datePickerField(ctx, l.departDate.isEmpty() ? "出发日期" : l.departDate, null, d -> l.departDate = d);
            LayoutParams dlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            dlp.leftMargin = UiKit.dp(ctx, 8);
            r2.addView(dateTv, dlp);

            if (legs.size() > 1) {
                TextView del = UiKit.btnGhost(ctx, "删", true, Models.RED, 0xFFE8C4BE);
                LayoutParams xlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                xlp.leftMargin = UiKit.dp(ctx, 6);
                del.setOnClickListener(v -> {
                    legs.remove(idx);
                    renderLegRows();
                });
                r2.addView(del, xlp);
            }
            card.addView(r2, r2Lp);

            LayoutParams clp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) clp.topMargin = UiKit.dp(ctx, 8);
            legRowsBox.addView(card, clp);
        }
    }

    private void autoMatchApply() {
        if ("TRAVEL_APPLY".equals(type) || step != 2 || sourceApplyId != null || spSourceApply == null) return;
        String kw = reason.replaceAll("出差申请|报销|费用|申请", "").trim();
        if (kw.length() < 4) return;
        List<TravelApplyBrief> applies = host.store().getApprovedApplies();
        String kwHead = kw.length() > 6 ? kw.substring(0, 6) : kw;
        for (int i = 0; i < applies.size(); i++) {
            TravelApplyBrief a = applies.get(i);
            String ar = a.reason.replaceAll("出差申请|报销|费用|申请", "").trim();
            if (ar.isEmpty()) continue;
            String arHead = ar.length() > 6 ? ar.substring(0, 6) : ar;
            if (ar.contains(kwHead) || kw.contains(arHead)) {
                sourceApplyId = a.id;
                spSourceApply.setSelection(i + 1);
                host.toast("已按事由自动关联出差申请 " + a.claimNo + "，请核对", false);
                break;
            }
        }
    }

    /* ---------------- 步骤 3：费用明细 + 发票上传 ---------------- */
    private void renderStep3() {
        Context ctx = getContext();
        LinearLayout card = UiKit.panel(ctx);

        if ("TRAVEL_APPLY".equals(type)) {
            LinearLayout hint = new LinearLayout(ctx);
            hint.setOrientation(LinearLayout.HORIZONTAL);
            hint.setBackground(UiKit.roundBg(ctx, Models.GREEN_L, 0xFFCDE2D0, 1f, 10f));
            hint.setPadding(UiKit.dp(ctx, 15), UiKit.dp(ctx, 15), UiKit.dp(ctx, 15), UiKit.dp(ctx, 15));
            hint.addView(IconFactory.iconView(ctx, "approved", 24, Models.GREEN));
            LinearLayout col = new LinearLayout(ctx);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(UiKit.text(ctx, "出差申请无需填写费用", 13.5f, Models.GREEN, true));
            TextView p = UiKit.text(ctx, "申请审批通过后，在「发起报销」中选择差旅报销并关联本申请，再填写费用明细与发票。步骤 4 将展示审批链路。", 12f, Models.INK_2, false);
            LayoutParams plp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            plp.topMargin = UiKit.dp(ctx, 4);
            col.addView(p, plp);
            LayoutParams clp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            clp.leftMargin = UiKit.dp(ctx, 12);
            hint.addView(col, clp);
            card.addView(hint);
        } else {
            if (expenses.isEmpty()) expenses.add(new ExpenseItem("TRANSPORT", "", null, ""));
            card.addView(sectionHeaderWithTag(ctx, "费用明细", "金额自动汇总为报销总额", "blue"));

            // 必填项红字常驻在明细区顶部：以前只弹一个 toast，容易漏看
            errExpZone = errorView(ctx);
            card.addView(errExpZone);

            expenseRowsBox = new LinearLayout(ctx);
            expenseRowsBox.setOrientation(LinearLayout.VERTICAL);
            card.addView(expenseRowsBox);

            // 合计行
            LinearLayout totRow = new LinearLayout(ctx);
            totRow.setOrientation(LinearLayout.HORIZONTAL);
            totRow.setGravity(Gravity.CENTER_VERTICAL);
            totRow.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 6));
            totRow.addView(UiKit.text(ctx, "报销金额合计", 13f, Models.INK_2, true), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            tvTotalAmount = UiKit.serifHeading(ctx, "—", 18f);
            tvTotalAmount.setTextColor(Models.PRIMARY);
            totRow.addView(tvTotalAmount);
            card.addView(totRow);

            TextView addE = UiKit.text(ctx, "＋ 添加费用明细", 13f, Models.PRIMARY, true);
            addE.setPadding(0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 10));
            addE.setClickable(true);
            addE.setOnClickListener(v -> {
                expenses.add(new ExpenseItem("", "", null, ""));
                renderExpenseRows();
            });
            card.addView(addE);
            renderExpenseRows();
            syncTotalAmount();

            View sep = UiKit.divider(ctx);
            LayoutParams sepLp = new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, UiKit.dp(ctx, 1)));
            sepLp.topMargin = UiKit.dp(ctx, 8);
            sepLp.bottomMargin = UiKit.dp(ctx, 14);
            card.addView(sep, sepLp);

            card.addView(sectionHeaderWithTag(ctx, "发票 / 票据", "上传即自动识别，可手工修正", "orange"));
            LinearLayout invActions = new LinearLayout(ctx);
            invActions.setOrientation(LinearLayout.HORIZONTAL);
            TextView uploadBtn = UiKit.btnGhost(ctx, "📎 上传识别", true);
            uploadBtn.setOnClickListener(v -> host.requestPickFile("*/*", this::onInvoicePicked));
            invActions.addView(uploadBtn);
            TextView scanBtn = UiKit.btnGhost(ctx, "⛶ 扫二维码", true);
            scanBtn.setOnClickListener(v -> startQrScan());
            LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            sblp.leftMargin = UiKit.dp(ctx, 8);
            invActions.addView(scanBtn, sblp);
            LayoutParams ulp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            ulp.topMargin = UiKit.dp(ctx, 6);
            ulp.bottomMargin = UiKit.dp(ctx, 10);
            card.addView(invActions, ulp);

            invRowsBox = new LinearLayout(ctx);
            invRowsBox.setOrientation(LinearLayout.VERTICAL);
            card.addView(invRowsBox);
            errInvZone = errorView(ctx);
            card.addView(errInvZone);
            renderInvoiceRows();
        }
        stepContainer.addView(card);

        LinearLayout foot = stepFooter(ctx);
        TextView prev = UiKit.btnGhost(ctx, "上一步", false);
        prev.setOnClickListener(v -> gotoStep(2));
        foot.addView(prev);
        TextView next = UiKit.btnPrimary(ctx, "下一步", false);
        LayoutParams nlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        nlp.leftMargin = UiKit.dp(ctx, 10);
        next.setOnClickListener(v -> {
            List<String> errs = validateStep3();
            if (!errs.isEmpty()) {
                host.toast("请完善以下必填项：" + joinUnique(errs), true);
                return;
            }
            double expTotal = 0;
            for (ExpenseItem e : expenses) if (e.amount != null) expTotal += e.amount;
            double invTotal = invoiceTotal();
            if (invTotal > 0 && Math.abs(invTotal - expTotal) > 0.01) {
                showInvError("! 发票合计 " + Models.money(invTotal) + " 与费用明细合计 "
                        + Models.money(expTotal) + " 不一致，请核对（可继续提交，财务会复核）");
            }
            checkExpenseDates(() -> gotoStep(4));
        });
        foot.addView(next, nlp);
        stepContainer.addView(foot);
    }

    private void renderExpenseRows() {
        Context ctx = getContext();
        expenseRowsBox.removeAllViews();
        List<DictItem> ets = host.store().dicts.get("EXPENSE_TYPE");
        List<String> labels = new ArrayList<>();
        labels.add("费用类型");
        for (DictItem d : ets) labels.add(d.dictLabel);

        for (int i = 0; i < expenses.size(); i++) {
            final int idx = i;
            ExpenseItem e = expenses.get(i);
            LinearLayout box = new LinearLayout(ctx);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE, 1f, 8f));
            box.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 10), UiKit.dp(ctx, 10), UiKit.dp(ctx, 10));

            LinearLayout r1 = new LinearLayout(ctx);
            r1.setOrientation(LinearLayout.HORIZONTAL);
            int sel = 0;
            for (int k = 0; k < ets.size(); k++) {
                if (ets.get(k).dictCode.equals(e.expenseTypeCode) || ets.get(k).dictLabel.equals(e.expenseTypeCode)) {
                    sel = k + 1; break;
                }
            }
            Spinner sp = styledSpinner(ctx, labels, sel);
            sp.setOnItemSelectedListener(new SimpleSelect(pos -> e.expenseTypeCode = pos == 0 ? "" : ets.get(pos - 1).dictCode));
            r1.addView(sp, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            TextView dateTv = datePickerField(ctx, e.occurredOn.isEmpty() ? "发生日期" : e.occurredOn, Models.todayStr(), d -> e.occurredOn = d);
            LayoutParams dlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            dlp.leftMargin = UiKit.dp(ctx, 8);
            r1.addView(dateTv, dlp);
            box.addView(r1);

            LinearLayout r2 = new LinearLayout(ctx);
            r2.setOrientation(LinearLayout.HORIZONTAL);
            r2.setGravity(Gravity.CENTER_VERTICAL);
            LayoutParams r2Lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            r2Lp.topMargin = UiKit.dp(ctx, 8);

            EditText amtEt = formInput(ctx, "金额（元）",
                    e.amount != null ? String.format(java.util.Locale.US, "%.2f", e.amount) : "");
            amtEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            amtEt.setFilters(amountFilters());
            amtEt.addTextChangedListener(new SimpleWatcher(s -> {
                try { e.amount = s.trim().isEmpty() ? null : Double.parseDouble(s.trim()); }
                catch (Exception ex) { e.amount = null; }
                syncTotalAmount();
                clearExpenseHint();
            }));
            r2.addView(amtEt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            EditText remEt = formInput(ctx, "说明（可选）", e.remark);
            remEt.addTextChangedListener(new SimpleWatcher(s -> e.remark = s));
            LayoutParams rmp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.2f);
            rmp.leftMargin = UiKit.dp(ctx, 8);
            r2.addView(remEt, rmp);

            if (expenses.size() > 1) {
                TextView del = UiKit.btnGhost(ctx, "删", true, Models.RED, 0xFFE8C4BE);
                LayoutParams xlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                xlp.leftMargin = UiKit.dp(ctx, 6);
                del.setOnClickListener(v -> {
                    expenses.remove(idx);
                    renderExpenseRows();
                    syncTotalAmount();
                    clearExpenseHint();   // 缺陷 17：删掉空行后，"第 N 笔缺…"的旧红字要一起收掉
                });
                r2.addView(del, xlp);
            }
            box.addView(r2, r2Lp);

            LayoutParams blp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) blp.topMargin = UiKit.dp(ctx, 8);
            expenseRowsBox.addView(box, blp);
        }
    }

    private void syncTotalAmount() {
        if (tvTotalAmount == null) return;
        double sum = 0;
        for (ExpenseItem e : expenses) if (e.amount != null && e.amount > 0) sum += e.amount;
        if (sum > 0) {
            tvTotalAmount.setText(Models.money(sum));
            tvTotalAmount.setTextColor(Models.PRIMARY);
        } else {
            tvTotalAmount.setText("—");
            tvTotalAmount.setTextColor(Models.INK_3);
        }
    }

    /* ---------------- 缺陷 17~20 的收口工具 ---------------- */

    /** 收掉发票区的校验红字：删除、改票号、改金额后立刻生效，避免留下过时提示。 */
    private void clearInvoiceHint() {
        if (errInvZone != null) {
            errInvZone.setText("");
            errInvZone.setVisibility(View.GONE);
        }
    }

    /** 收掉费用明细区的校验红字，同上。 */
    private void clearExpenseHint() {
        if (errExpZone != null) {
            errExpZone.setText("");
            errExpZone.setVisibility(View.GONE);
        }
    }

    /**
     * 金额输入过滤（缺陷 20）：整数最多 10 位、小数最多 2 位。
     * 以前能录进 32.004400153130，界面按 %.2f 显示成 ¥32.00，把异常值盖住了。
     */
    private static InputFilter[] amountFilters() {
        return new InputFilter[]{(source, start, end, dest, dstart, dend) -> {
            String next = dest.subSequence(0, dstart).toString()
                    + source.subSequence(start, end).toString()
                    + dest.subSequence(dend, dest.length()).toString();
            if (next.isEmpty()) return null;
            return next.matches("\\d{0,10}(\\.\\d{0,2})?") ? null : "";
        }};
    }

    /**
     * 一键把发票金额与开票日期填进费用明细（缺陷 19）。
     * 优先填第一笔空明细，没有就新建一笔，费用类型沿用默认「交通费」。
     */
    private void applyInvoiceToExpense(InvoiceItem inv) {
        if (inv == null || inv.amount == null || inv.amount <= 0) {
            host.toast("这张发票还没有金额，先识别或手工填写", true);
            return;
        }
        if ("TRAVEL_APPLY".equals(type)) {
            host.toast("出差申请不填费用明细", true);
            return;
        }
        ExpenseItem target = null;
        for (ExpenseItem e : expenses) {
            if (e.amount == null && e.occurredOn.isEmpty()) { target = e; break; }
        }
        if (target == null) {
            target = new ExpenseItem("TRANSPORT", "", null, "");
            expenses.add(target);
        }
        target.amount = inv.amount;
        if (inv.issueDate != null && !inv.issueDate.isEmpty()) target.occurredOn = inv.issueDate;
        if (target.remark == null || target.remark.trim().isEmpty()) {
            target.remark = inv.invoiceNo == null || inv.invoiceNo.isEmpty() ? "发票" : "票号 " + inv.invoiceNo;
        }
        renderExpenseRows();
        syncTotalAmount();
        clearExpenseHint();
        host.toast("已带入费用明细：" + Models.money(inv.amount)
                + (inv.issueDate == null || inv.issueDate.isEmpty() ? "" : " · " + inv.issueDate), false);
    }

    private void renderInvoiceRows() {
        Context ctx = getContext();
        invRowsBox.removeAllViews();
        if (invoices.isEmpty()) {
            TextView empty = UiKit.text(ctx, "尚未上传发票，请上传第一张发票", 12.5f, Models.INK_3, false);
            empty.setGravity(Gravity.CENTER);
            empty.setBackground(UiKit.dashedBg(ctx, Models.SUBTLE, Models.LINE_2, 10f));
            empty.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 20), UiKit.dp(ctx, 14), UiKit.dp(ctx, 20));
            invRowsBox.addView(empty, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            // 删掉最后一张发票后，上一轮校验留下的红字要一并清掉，避免"尚未上传"与旧报错同时出现
            clearInvoiceHint();
            return;
        }
        for (int i = 0; i < invoices.size(); i++) {
            final int idx = i;
            InvoiceItem inv = invoices.get(i);
            LinearLayout item = new LinearLayout(ctx);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE, 1f, 9f));
            item.setPadding(UiKit.dp(ctx, 11), UiKit.dp(ctx, 10), UiKit.dp(ctx, 11), UiKit.dp(ctx, 10));

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(UiKit.iconBadge(ctx, "receipt", "green", 34, 17));
            TextView fn = UiKit.text(ctx, inv.fileName.isEmpty() ? ("发票 #" + (i + 1)) : inv.fileName, 12.5f, Models.INK, true);
            fn.setSingleLine(true);
            fn.setEllipsize(android.text.TextUtils.TruncateAt.END);   // 三个按钮占位后文件名压成一行，末尾省略
            LayoutParams flp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            flp.leftMargin = UiKit.dp(ctx, 8);
            top.addView(fn, flp);
            TextView again = UiKit.btnGhost(ctx, "重新识别", true);
            again.setOnClickListener(v -> reRecognize(inv));
            LinearLayout.LayoutParams aglp = new LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            aglp.leftMargin = UiKit.dp(ctx, 6);
            top.addView(again, aglp);
            // 缺陷 19：识别/扫码拿到的金额与开票日期一键落进费用明细，省掉手抄一遍
            if (inv.amount != null && inv.amount > 0) {
                TextView push = UiKit.btnGhost(ctx, "带入", true, Models.PRIMARY, 0xFFCFE0DA);
                push.setOnClickListener(v -> applyInvoiceToExpense(inv));
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                        LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                plp.leftMargin = UiKit.dp(ctx, 6);
                top.addView(push, plp);
            }
            TextView del = UiKit.btnGhost(ctx, "删除", true, Models.RED, 0xFFE8C4BE);
            del.setOnClickListener(v -> {
                invoices.remove(idx);
                renderInvoiceRows();
                clearInvoiceHint();   // 缺陷 17：删完立刻收掉"已被占用/缺字段"的旧红字
            });
            top.addView(del);
            item.addView(top);

            TextView meta = UiKit.text(ctx, invoiceStatusText(inv), 11.5f, invoiceStatusColor(inv), false);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            mlp.topMargin = UiKit.dp(ctx, 5);
            item.addView(meta, mlp);

            LinearLayout g1 = new LinearLayout(ctx); g1.setOrientation(LinearLayout.HORIZONTAL);
            LayoutParams g1Lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            g1Lp.topMargin = UiKit.dp(ctx, 8);
            EditText noEt = formInput(ctx, "发票号码", inv.invoiceNo);
            noEt.addTextChangedListener(new SimpleWatcher(s -> { inv.invoiceNo = s; clearInvoiceHint(); }));
            g1.addView(noEt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            EditText codeEt = formInput(ctx, inv.invoiceCode,
                    inv.invoiceNo != null && inv.invoiceNo.trim().length() == 20 ? "全电发票可不填" : "发票代码");
            codeEt.addTextChangedListener(new SimpleWatcher(s -> { inv.invoiceCode = s; clearInvoiceHint(); }));
            LayoutParams cLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f); cLp.leftMargin = UiKit.dp(ctx, 8);
            g1.addView(codeEt, cLp);
            item.addView(g1, g1Lp);

            LinearLayout g2 = new LinearLayout(ctx); g2.setOrientation(LinearLayout.HORIZONTAL);
            LayoutParams g2Lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            g2Lp.topMargin = UiKit.dp(ctx, 8);
            EditText amtEt = formInput(ctx, "金额（元）",
                    inv.amount != null ? String.format(java.util.Locale.US, "%.2f", inv.amount) : "");
            amtEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            amtEt.setFilters(amountFilters());
            amtEt.addTextChangedListener(new SimpleWatcher(s -> {
                try { inv.amount = s.trim().isEmpty() ? null : Double.parseDouble(s.trim()); }
                catch (Exception ex) { inv.amount = null; }
                clearInvoiceHint();
            }));
            g2.addView(amtEt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            TextView dtTv = datePickerField(ctx, inv.issueDate.isEmpty() ? "开票日期" : inv.issueDate, Models.todayStr(), d -> inv.issueDate = d);
            LayoutParams dLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f); dLp.leftMargin = UiKit.dp(ctx, 8);
            g2.addView(dtTv, dLp);
            item.addView(g2, g2Lp);

            LayoutParams ilp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) ilp.topMargin = UiKit.dp(ctx, 8);
            invRowsBox.addView(item, ilp);
        }
    }

    /* ---------------- 发票识别链路（P0-OCR-02 / P1-OCR-08~10） ---------------- */

    /** 上传回调：先落盘，再异步识别；识别失败不阻断，转手工填写。 */
    private void onInvoicePicked(Uri uri, String displayName) {
        if (uri == null) {
            host.toast("未拿到文件，请重新选择", true);
            return;
        }
        InvoiceItem inv = new InvoiceItem();
        inv.id = System.currentTimeMillis();
        inv.fileId = inv.id;
        inv.fileName = (displayName == null || displayName.isEmpty()) ? "发票附件" : displayName;
        inv.source = "OCR";
        inv.ocrStatus = "PENDING";
        invoices.add(inv);
        renderInvoiceRows();
        if (errInvZone != null) errInvZone.setVisibility(View.GONE);
        if (!OcrConfig.ready(getContext())) {
            inv.ocrStatus = "MANUAL";
            renderInvoiceRows();
            host.toast("未配置腾讯云密钥，已转手工填写（侧栏「票据识别」可配置）", true);
            return;
        }
        host.toast("已添加发票，正在识别…", false);
        runOcr(inv, uri);
    }

    private void runOcr(final InvoiceItem inv, final Uri uri) {
        final Context ctx = getContext();
        OCR_POOL.execute(() -> {
            InvoiceOcrService.OutcomeHolder holder = new InvoiceOcrService.OutcomeHolder();
            File saved = InvoiceOcrService.persistAndRecognize(ctx, uri, inv.fileName, holder);
            ui.post(() -> applyOutcome(inv, saved, holder.outcome));
        });
    }

    private void reRecognize(final InvoiceItem inv) {
        if (inv.filePath == null || inv.filePath.isEmpty()) {
            host.toast("这张发票没有附件，无法重新识别", true);
            return;
        }
        if (!OcrConfig.ready(getContext())) {
            host.toast("未配置腾讯云密钥，先到侧栏「票据识别」配置", true);
            return;
        }
        inv.ocrStatus = "PENDING";
        renderInvoiceRows();
        final Context ctx = getContext();
        final File file = new File(inv.filePath);
        OCR_POOL.execute(() -> {
            InvoiceOcrService.Outcome out = InvoiceOcrService.recognizeFile(ctx, file);
            ui.post(() -> applyOutcome(inv, file, out));
        });
    }

    /** 识别回调：成功则回填并留原值，失败只标记状态，用户仍可手工填写。 */
    private void applyOutcome(InvoiceItem inv, File saved, InvoiceOcrService.Outcome out) {
        if (!isAttachedToWindow()) return;   // 页面已销毁，丢弃回调（P3-OCR-17）
        if (saved != null && saved.exists()) {
            inv.filePath = saved.getAbsolutePath();
            inv.mimeType = saved.getName().toLowerCase(Locale.US).endsWith(".pdf")
                    ? "application/pdf" : "image/jpeg";
        }
        boolean ok = out != null && out.error == null && !out.drafts.isEmpty();

        Models.OcrRecord rec = new Models.OcrRecord();
        rec.fileName = inv.fileName;
        rec.provider = out == null ? "" : out.provider;
        rec.durationMs = out == null ? 0 : out.costMs;
        rec.requestId = out == null ? "" : out.requestId;
        rec.status = ok ? "SUCCESS" : "FAILED";
        rec.operator = host.store().user != null ? host.store().user.realName : "";

        if (!ok) {
            inv.ocrStatus = "FAILED";
            if (out != null && !out.provider.isEmpty()) {
                inv.ocrProvider = out.provider + " · " + out.costMs + "ms";
            }
            String msg = (out == null || out.error == null) ? "未识别到票据内容，请手工填写" : out.error;
            rec.message = msg;
            host.store().addOcrRecord(rec);
            renderInvoiceRows();
            host.toast(msg, true);
            return;
        }

        InvoiceDraft first = out.drafts.get(0);
        first.applyTo(inv);
        inv.ocrProvider = out.provider + " · " + out.costMs + "ms";
        rec.invoiceNo = first.number;
        rec.typeLabel = first.typeLabel;
        rec.message = out.summary();

        // 一页多票（PDF 多页 / 混贴）：其余各张自动落成独立发票
        for (int i = 1; i < out.drafts.size(); i++) {
            InvoiceItem extra = new InvoiceItem();
            extra.id = System.currentTimeMillis() + i;
            extra.fileId = extra.id;
            extra.fileName = inv.fileName + " · 第" + (i + 1) + "张";
            extra.filePath = inv.filePath;
            extra.mimeType = inv.mimeType;
            out.drafts.get(i).applyTo(extra);
            extra.ocrProvider = inv.ocrProvider;
            invoices.add(extra);
        }
        host.store().addOcrRecord(rec);
        renderInvoiceRows();
        if (inv.qrRaw != null && !inv.qrRaw.isEmpty()) crossCheckQr(inv);
        host.toast("识别完成：" + first.summary() + "（可手工修正）", false);
        if (errInvZone != null) errInvZone.setVisibility(View.GONE);
    }

    /** 扫码入口：拿到原始二维码串后解析并填票（P1-OCR-08/09）。 */
    private void startQrScan() {
        host.scanInvoiceQr((raw, error) -> {
            if (error != null) {
                host.toast(error, true);
                return;
            }
            InvoiceQrParser.QrResult qr = InvoiceQrParser.parse(raw);
            if (!qr.valid) {
                host.toast(qr.hint.isEmpty() ? "无法识别的二维码" : qr.hint, true);
                return;
            }
            InvoiceItem target = null;
            for (InvoiceItem inv : invoices) {
                if (inv.invoiceNo == null || inv.invoiceNo.isEmpty()) {
                    target = inv;
                    break;
                }
            }
            if (target == null) {
                target = new InvoiceItem();
                target.id = System.currentTimeMillis();
                target.fileId = target.id;
                target.fileName = "扫码发票 " + qr.number;
                target.ocrStatus = "MANUAL";
                invoices.add(target);
            }
            target.source = "SCAN";
            target.qrRaw = qr.raw;
            if (!qr.code.isEmpty()) target.invoiceCode = qr.code;
            if (!qr.number.isEmpty()) target.invoiceNo = qr.number;
            if (!qr.date.isEmpty()) target.issueDate = qr.date;
            if (!qr.checkCode.isEmpty()) target.checkCode = qr.checkCode;
            if (qr.amount != null) target.amount = qr.amount;
            renderInvoiceRows();
            if (errInvZone != null) errInvZone.setVisibility(View.GONE);
            crossCheckQr(target);
        });
    }

    /** 手工修正后重新比对：仅当这一行确实扫过二维码（有 qrRaw）才做。 */
    private void recheckQrIfAny(InvoiceItem inv) {
        if (inv == null || inv.qrRaw == null || inv.qrRaw.isEmpty()) return;
        crossCheckQr(inv);
    }

    /**
     * 只算差异，不动界面。返回 null 表示一致或没有可比对的内容。
     * 校验阶段（点「下一步」）必须用这个，不能在上面叠 renderInvoiceRows()：
     * 输入法还开着时重建 EditText 会触发 hasEditorInFocusSearchDirection 递归，直接 StackOverflow 崩掉。
     */
    private String qrMismatch(InvoiceItem inv) {
        if (inv == null || inv.qrRaw == null || inv.qrRaw.isEmpty()) return null;
        InvoiceQrParser.QrResult qr = InvoiceQrParser.parse(inv.qrRaw);
        if (!qr.valid) return null;
        List<String> diffs = new ArrayList<>();
        if (!qr.number.isEmpty() && inv.invoiceNo != null && !inv.invoiceNo.isEmpty()
                && !qr.number.equals(inv.invoiceNo.trim())) {
            diffs.add("票号 " + inv.invoiceNo + " ≠ 二维码 " + qr.number);
        }
        if (qr.amount != null && inv.amount != null && Math.abs(qr.amount - inv.amount) > 0.01) {
            diffs.add("金额 " + Models.money(inv.amount) + " ≠ 二维码 " + Models.money(qr.amount));
        }
        return diffs.isEmpty() ? null : "票面与二维码不符：" + android.text.TextUtils.join("；", diffs);
    }

    /** 票面（OCR）与二维码交叉校验，不一致即视为被改图（P1-OCR-10）。 */
    private boolean crossCheckQr(InvoiceItem inv) {
        if (inv.qrRaw == null || inv.qrRaw.isEmpty()) return true;
        String mismatch = qrMismatch(inv);
        if (mismatch == null) {
            if ("FAILED".equals(inv.verifyStatus)) {
                // 改回与二维码一致后，撤掉上一轮的不符拦截
                inv.verifyStatus = "";
                inv.verifyMessage = "";
                renderInvoiceRows();
            }
            if (invoiceRowsAttached()) host.toast("票面与二维码一致，校验通过", false);
            return true;
        }
        inv.verifyStatus = "FAILED";
        inv.verifyMessage = mismatch;
        if (invoiceRowsAttached()) {
            renderInvoiceRows();
            host.toast(mismatch, true);
        }
        return false;
    }

    /** 发票行区域还挂在窗口上时才允许重建界面，避免收尾阶段误触发渲染。 */
    private boolean invoiceRowsAttached() {
        return invRowsBox != null && invRowsBox.isAttachedToWindow();
    }

    private String invoiceStatusText(InvoiceItem inv) {
        StringBuilder sb = new StringBuilder();
        if ("PENDING".equals(inv.ocrStatus)) {
            sb.append("识别中…");
        } else if ("SUCCESS".equals(inv.ocrStatus)) {
            sb.append("OCR 已识别");
        } else if ("FAILED".equals(inv.ocrStatus)) {
            sb.append("识别失败，已转手工填写");
        } else {
            sb.append("SCAN".equals(inv.source) ? "扫码填入" : "手工填写");
        }
        if (inv.ocrProvider != null && !inv.ocrProvider.isEmpty()) {
            sb.append(" · ").append(inv.ocrProvider);
        }
        Double rawAmt = TencentOcrClient.parseMoney(inv.ocrRawAmount);
        if (rawAmt != null && inv.amount != null && Math.abs(inv.amount - rawAmt) > 0.001) {
            sb.append(" · 原识别值 ").append(inv.ocrRawAmount);
        }
        if ("FAILED".equals(inv.verifyStatus) && inv.verifyMessage != null && !inv.verifyMessage.isEmpty()) {
            sb.append("\n⚠ ").append(inv.verifyMessage);
        } else if ("SUCCESS".equals(inv.verifyStatus)) {
            sb.append(" · 已验真");
        }
        return sb.toString();
    }

    private int invoiceStatusColor(InvoiceItem inv) {
        if ("FAILED".equals(inv.ocrStatus) || "FAILED".equals(inv.verifyStatus)) return Models.RED;
        if ("SUCCESS".equals(inv.ocrStatus)) return Models.GREEN;
        if ("PENDING".equals(inv.ocrStatus)) return Models.ORANGE;
        return Models.INK_3;
    }

    /* ---------------- 步骤 4：单据摘要 + 审批链路预览 + 提交 ---------------- */
    private void renderStep4() {
        Context ctx = getContext();
        AppStore st = host.store();
        boolean isApply = "TRAVEL_APPLY".equals(type);

        // 单据摘要
        LinearLayout sumCard = UiKit.panel(ctx);
        sumCard.addView(UiKit.text(ctx, "单据摘要", 15f, Models.INK, true));
        List<String[]> rows = new ArrayList<>();
        ClaimTypeInfo tInfo = Models.TYPES.get(type);
        rows.add(new String[]{"单据类型", tInfo != null ? tInfo.label : type});
        rows.add(new String[]{"出差 / 报销事由", reason.isEmpty() ? "—" : reason});
        rows.add(new String[]{"申请人", st.user != null ? st.user.realName : "—"});
        if (isApply) {
            String pName = "—";
            for (ProjectItem p : st.projects) if (projectId != null && p.id == projectId) pName = p.code + " · " + p.name;
            rows.add(new String[]{"关联项目", pName});
            rows.add(new String[]{"出差日期", dateStart + " 至 " + dateEnd});
            rows.add(new String[]{"出差人", persons.size() + " 人"});
            rows.add(new String[]{"行程", legs.size() + " 段"});
        } else {
            String saNo = "—";
            for (TravelApplyBrief a : st.getApprovedApplies()) if (sourceApplyId != null && a.id == sourceApplyId) saNo = a.claimNo;
            double total = 0;
            for (ExpenseItem e : expenses) if (e.amount != null) total += e.amount;
            rows.add(new String[]{"关联申请", saNo});
            rows.add(new String[]{"报销金额", total > 0 ? Models.money(total) : "—"});
            rows.add(new String[]{"费用明细", expenses.size() + " 条"});
            rows.add(new String[]{"发票", invoices.size() + " 张"});
            rows.add(new String[]{"收款账户", (payeeBank.isEmpty() ? "—" : payeeBank) + " " + payeeAccount});
        }
        for (String[] r : rows) {
            LinearLayout tr = new LinearLayout(ctx);
            tr.setOrientation(LinearLayout.HORIZONTAL);
            tr.setPadding(0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8));
            tr.addView(UiKit.text(ctx, r[0], 13f, Models.INK_3, false), new LayoutParams(UiKit.dp(ctx, 108), LayoutParams.WRAP_CONTENT));
            TextView val = UiKit.text(ctx, r[1], 13f, Models.INK, true);
            val.setGravity(Gravity.END);
            tr.addView(val, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            sumCard.addView(tr);
            sumCard.addView(UiKit.divider(ctx));
        }
        stepContainer.addView(sumCard);

        // 审批链路预览
        LinearLayout chainCard = UiKit.panel(ctx);
        LayoutParams ccLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        ccLp.topMargin = UiKit.dp(ctx, 14);
        chainCard.addView(sectionHeaderWithTag(ctx, "审批链路预览", "系统按类型与金额自动路由", "blue"));

        List<ChainPreviewNode> nodes = Models.mockChainPreview(type, st.user != null ? st.user.identity : "teacher");
        for (int i = 0; i < nodes.size(); i++) {
            ChainPreviewNode n = nodes.get(i);
            chainCard.addView(chainRow(ctx, i == 0 ? "●" : String.valueOf(i + 1), i == 0 ? Models.PRIMARY : Models.MUTED,
                    i == 0 ? Color.WHITE : Models.INK_3, n.nodeName, i == 0 ? "首个节点" : null, "处理人：" + n.realName, true));
        }
        chainCard.addView(chainRow(ctx, "✓", Models.GREEN, Color.WHITE, "流程办结", null,
                "全部节点通过后单据归档" + ("TRAVEL_CLAIM".equals(type) ? "，财务确认发票后完成" : ""), false));

        TextView ccTip = UiKit.text(ctx, "抄送功能二期上线：一期审批人自动路由，暂不支持手动添加抄送人。", 12f, Models.INK_3, false);
        ccTip.setBackground(UiKit.dashedBg(ctx, 0xFFF7F5EE, Models.LINE_2, 8f));
        ccTip.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 9), UiKit.dp(ctx, 12), UiKit.dp(ctx, 9));
        LayoutParams ctp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        ctp.topMargin = UiKit.dp(ctx, 12);
        chainCard.addView(ccTip, ctp);

        LinearLayout sec = new LinearLayout(ctx);
        sec.setOrientation(LinearLayout.HORIZONTAL);
        sec.setGravity(Gravity.CENTER_VERTICAL);
        sec.setBackground(UiKit.roundBg(ctx, Models.MUTED, Models.LINE, 1f, 8f));
        sec.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 10), UiKit.dp(ctx, 12), UiKit.dp(ctx, 10));
        sec.addView(IconFactory.iconView(ctx, "lock", 16, Models.GREEN));
        TextView secTv = UiKit.text(ctx, "全程电子确认签署，数据加密存储，操作留痕可审计", 12f, Models.INK_2, false);
        LayoutParams slp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        slp.leftMargin = UiKit.dp(ctx, 8);
        sec.addView(secTv, slp);
        LayoutParams secLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        secLp.topMargin = UiKit.dp(ctx, 10);
        chainCard.addView(sec, secLp);
        stepContainer.addView(chainCard, ccLp);

        LinearLayout foot = stepFooter(ctx);
        TextView prev = UiKit.btnGhost(ctx, "上一步", false);
        prev.setOnClickListener(v -> gotoStep(3));
        foot.addView(prev);

        TextView draftBtn = UiKit.btnGhost(ctx, "保存草稿", false);
        LayoutParams dlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = UiKit.dp(ctx, 8);
        draftBtn.setOnClickListener(v -> doSave(true));
        foot.addView(draftBtn, dlp);

        TextView submitBtn = UiKit.btnPrimary(ctx, "确认提交", false);
        LayoutParams sblp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        sblp.leftMargin = UiKit.dp(ctx, 8);
        submitBtn.setOnClickListener(v -> doSave(false));
        foot.addView(submitBtn, sblp);
        stepContainer.addView(foot);
    }

    private void doSave(boolean asDraft) {
        List<String> errs = new ArrayList<>();
        if (reason.trim().isEmpty()) errs.add("事由");
        if ("TRAVEL_APPLY".equals(type)) {
            if (projectId == null) errs.add("项目");
            if (dateStart.isEmpty() || dateEnd.isEmpty()) errs.add("日期");
        } else {
            if (sourceApplyId == null) errs.add("关联申请");
            if (payeeBank.isEmpty()) errs.add("收款银行");
            if (!payeeAccount.matches("^\\d{19}$") || !Models.luhnValid(payeeAccount)) errs.add("卡号");
            double tot = 0;
            for (ExpenseItem e : expenses) if (e.amount != null) tot += e.amount;
            if (tot <= 0) errs.add("费用金额");
            if (invoices.isEmpty()) errs.add("发票");
        }
        if (!errs.isEmpty()) {
            host.toast("请完善以下必填项：" + joinUnique(errs), true);
            return;
        }
        ClaimRow created = host.store().saveOrSubmitClaim(
                asDraft, editClaimId, type, reason, projectId, dateStart, dateEnd, remark2,
                sourceApplyId, payeeBank, payeeAccount, persons, legs, expenses, invoices);
        host.refreshChrome();
        if (asDraft) {
            editClaimId = created.id;
            host.toast("草稿已保存（演示模式）", false);
        } else {
            reset();
            host.go("mine");
            host.toast("提交成功！单据已流转至" + created.currentAssigneeName + "（演示模式）", false);
        }
    }

    /* ---------------- 严格分步校验与核对 ---------------- */
    private List<String> validateStep2() {
        List<String> errs = new ArrayList<>();
        if (reason.trim().isEmpty()) {
            showErr(etReason, errReason, "请填写报销 / 出差事由");
            errs.add("事由");
        }
        if ("TRAVEL_APPLY".equals(type)) {
            if (projectId == null) {
                showErr(spProject, errProject, "请选择关联项目 / 预算编号");
                errs.add("项目");
            }
            if (dateStart.isEmpty()) {
                showErr(tvDateStart, errDateStart, "请选择开始日期");
                errs.add("开始日期");
            }
            if (dateEnd.isEmpty()) {
                showErr(tvDateEnd, errDateEnd, "请选择结束日期");
                errs.add("结束日期");
            }
            if (!dateStart.isEmpty() && !dateEnd.isEmpty() && dateEnd.compareTo(dateStart) < 0) {
                showErr(tvDateEnd, errDateEnd, "结束日期不能早于开始日期");
                errs.add("日期顺序");
            }
            for (PersonItem p : persons) {
                if (p.personType.isEmpty()) errs.add("出差人类型");
                else if (!p.isApplicant && p.guestName.trim().isEmpty()) errs.add("出差人姓名");
            }
            for (LegItem l : legs) {
                if (l.fromPlace.trim().isEmpty() || l.toPlace.trim().isEmpty() || l.transportCode.isEmpty() || l.departDate.isEmpty()) {
                    errs.add("行程");
                }
            }
        } else {
            if (sourceApplyId == null) {
                showErr(spSourceApply, errSourceApply, "请选择关联的已通过出差申请");
                errs.add("关联申请");
            }
            if (payeeBank.isEmpty()) {
                showErr(spBank, errBank, "请选择收款银行");
                errs.add("收款银行");
            }
            if (payeeAccount.isEmpty()) {
                showErr(etAccount, errAccount, "请填写本人银行卡号");
                errs.add("卡号");
            } else if (!payeeAccount.matches("^\\d{19}$")) {
                showErr(etAccount, errAccount, "卡号必须为 19 位数字（当前 " + payeeAccount.length() + " 位）");
                errs.add("卡号位数");
            } else if (!Models.luhnValid(payeeAccount)) {
                showErr(etAccount, errAccount, "卡号校验未通过（Luhn 校验码不符），请核对");
                errs.add("卡号校验");
            }
        }
        return errs;
    }

    private List<String> validateStep3() {
        List<String> errs = new ArrayList<>();
        if ("TRAVEL_APPLY".equals(type)) return errs;
        if (expenses.isEmpty()) errs.add("费用明细");
        double total = 0;
        List<String> expErrs = new ArrayList<>();
        for (int i = 0; i < expenses.size(); i++) {
            ExpenseItem e = expenses.get(i);
            String prefix = expenses.size() > 1 ? ("第 " + (i + 1) + " 笔") : "";
            if (e.expenseTypeCode.isEmpty()) {
                errs.add("费用类型");
                expErrs.add(prefix + "缺费用类型");
            }
            if (e.occurredOn.isEmpty()) {
                errs.add("发生日期");
                expErrs.add(prefix + "缺发生日期");
            }
            if (e.amount == null || e.amount <= 0) {
                errs.add("费用金额");
                expErrs.add(prefix + "缺费用金额");
            } else {
                total += e.amount;
            }
        }
        // 明细问题常驻红字，不再只靠 toast（toast 一闪而过，容易被当成"点了没反应"）
        if (errExpZone != null) {
            if (expErrs.isEmpty()) {
                errExpZone.setText("");
                errExpZone.setVisibility(View.GONE);
            } else {
                errExpZone.setText("! 请完善费用明细：" + android.text.TextUtils.join("；", expErrs));
                errExpZone.setVisibility(View.VISIBLE);
            }
        }
        if (invoices.isEmpty()) {
            showInvError("! 请至少上传一张发票");
            errs.add("发票（还没上传）");
        } else {
            List<String> invErrs = new ArrayList<>();
            for (int i = 0; i < invoices.size(); i++) {
                InvoiceItem inv = invoices.get(i);
                String missing = inv.missingField();
                if (!missing.isEmpty()) invErrs.add("第 " + (i + 1) + " 张缺" + missing);
                AppStore.InvoiceHit hit = host.store().findInvoiceOwner(
                        inv.invoiceCode, inv.invoiceNo, editClaimId == null ? -1L : editClaimId);
                if (hit != null) {
                    invErrs.add("第 " + (i + 1) + " 张发票 " + inv.invoiceNo + " 已被 " + hit.describe() + " 占用");
                }
                // 已扫过二维码的发票：提交前强制再比对一次，防止手工改票面绕过校验
                String mismatch = qrMismatch(inv);
                if (mismatch != null) {
                    inv.verifyStatus = "FAILED";
                    inv.verifyMessage = mismatch;
                    invErrs.add("第 " + (i + 1) + " 张" + mismatch);
                }
            }
            if (!invErrs.isEmpty()) {
                showInvError("! " + android.text.TextUtils.join("\n! ", invErrs));
                // 缺陷 18：toast 只说"发票要素"等于没说，直接把第一条原因带出去
                errs.add("发票：" + invErrs.get(0));
            } else if (errInvZone != null) {
                errInvZone.setVisibility(View.GONE);
            }
        }
        if (total <= 0) errs.add("报销金额需大于 0");
        return errs;
    }

    private void showInvError(String msg) {
        if (errInvZone == null) return;
        errInvZone.setText(msg);
        errInvZone.setVisibility(View.VISIBLE);
    }

    /** 发票金额合计，用于与费用明细合计对账（P2-OCR-14）。 */
    private double invoiceTotal() {
        double sum = 0;
        for (InvoiceItem inv : invoices) if (inv.amount != null && inv.amount > 0) sum += inv.amount;
        return sum;
    }

    private void checkExpenseDates(Runnable onPass) {
        if ("TRAVEL_APPLY".equals(type)) { onPass.run(); return; }
        String today = Models.todayStr();
        for (ExpenseItem e : expenses) {
            if (!e.occurredOn.isEmpty() && e.occurredOn.compareTo(today) > 0) {
                host.toast("发生日期 " + e.occurredOn + " 晚于今天，报销不可提前申请，请修改", true);
                return;
            }
        }
        List<String> warnings = new ArrayList<>();
        TravelApplyBrief sa = null;
        for (TravelApplyBrief a : host.store().getApprovedApplies()) {
            if (sourceApplyId != null && a.id == sourceApplyId) { sa = a; break; }
        }
        if (sa != null) {
            if (!sa.startDate.isEmpty() && !sa.endDate.isEmpty()) {
                List<ExpenseItem> out = new ArrayList<>();
                for (ExpenseItem e : expenses) {
                    if (!e.occurredOn.isEmpty() && (e.occurredOn.compareTo(sa.startDate) < 0 || e.occurredOn.compareTo(sa.endDate) > 0)) {
                        out.add(e);
                    }
                }
                if (!out.isEmpty()) {
                    warnings.add("• 时间不一致：费用发生日期（" + out.get(0).occurredOn + (out.size() > 1 ? " 等 " + out.size() + " 笔" : "")
                            + "）不在出差申请 " + sa.claimNo + " 的出差时间（" + sa.startDate + " 至 " + sa.endDate + "）范围内。");
                }
            }
            List<String> myB = Models.reasonBigrams(reason);
            List<String> saB = Models.reasonBigrams(sa.reason);
            if (!myB.isEmpty() && !saB.isEmpty()) {
                boolean any = false;
                for (String b : myB) if (saB.contains(b)) { any = true; break; }
                if (!any) {
                    warnings.add("• 事由不一致：报销事由「" + reason.trim() + "」与关联出差申请事由「" + sa.reason + "」内容不对应，请确认是否选错了关联申请。");
                }
            }
        }
        if (!warnings.isEmpty()) {
            StringBuilder msg = new StringBuilder("关联出差申请内容核对提醒：\n\n");
            for (String w : warnings) msg.append(w).append("\n");
            msg.append("\n若实际行程 / 事由确有变动，可点击「确定」继续提交；点击「取消」返回修改。");
            new AlertDialog.Builder(getContext())
                    .setTitle("内容一致性核对")
                    .setMessage(msg.toString())
                    .setPositiveButton("确定", (d, w) -> onPass.run())
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        onPass.run();
    }

    /* ---------------- 表单 JSON 导出 / 导入 ---------------- */
    private void exportFormJson() {
        try {
            JSONObject payload = new JSONObject();
            payload.put("reason", reason);
            if ("TRAVEL_APPLY".equals(type)) {
                if (projectId != null) payload.put("projectId", projectId);
                payload.put("startDate", dateStart);
                payload.put("endDate", dateEnd);
                payload.put("remark", remark2);
                JSONArray pa = new JSONArray(); for (PersonItem p : persons) pa.put(p.toJson());
                payload.put("persons", pa);
                JSONArray la = new JSONArray(); for (LegItem l : legs) la.put(l.toJson());
                payload.put("legs", la);
            } else {
                if (sourceApplyId != null) payload.put("sourceApplyId", sourceApplyId);
                payload.put("payeeBank", payeeBank);
                payload.put("payeeAccount", payeeAccount);
                JSONArray ea = new JSONArray(); for (ExpenseItem e : expenses) ea.put(e.toJson());
                payload.put("expenses", ea);
                JSONArray ia = new JSONArray(); for (InvoiceItem i : invoices) ia.put(i.toJson());
                payload.put("invoices", ia);
            }
            JSONObject wrap = new JSONObject();
            wrap.put("__form", "zhx_claim_v1");
            wrap.put("type", type);
            wrap.put("typeLabel", Models.CLAIM_TYPE_LABEL.getOrDefault(type, type));
            wrap.put("exportedAt", Models.fmtNow());
            wrap.put("payload", payload);

            File f = host.store().exportFormJson("报销单_" + (editClaimId != null ? editClaimId : "草稿") + ".json", wrap.toString(2));
            host.toast("表单已导出\n" + f.getAbsolutePath(), false);
        } catch (Exception e) {
            host.toast("导出失败：" + e.getMessage(), true);
        }
    }

    private void importFormJson(Uri uri) {
        try (InputStream is = getContext().getContentResolver().openInputStream(uri);
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
            JSONObject data = new JSONObject(sb.toString());
            JSONObject p = data.optJSONObject("payload");
            if (p == null) p = data;
            String dt = data.optString("type", "");
            if (Models.TYPES.containsKey(dt)) type = dt;
            reason = p.optString("reason", reason);
            remark2 = p.optString("remark", remark2);
            if (p.has("startDate")) dateStart = p.optString("startDate", dateStart);
            if (p.has("endDate")) dateEnd = p.optString("endDate", dateEnd);
            if (p.has("payeeBank")) payeeBank = p.optString("payeeBank", payeeBank);
            if (p.has("payeeAccount")) payeeAccount = p.optString("payeeAccount", payeeAccount);
            JSONArray pa = p.optJSONArray("persons");
            if (pa != null) { persons.clear(); for (int i = 0; i < pa.length(); i++) persons.add(PersonItem.fromJson(pa.optJSONObject(i))); }
            JSONArray la = p.optJSONArray("legs");
            if (la != null) { legs.clear(); for (int i = 0; i < la.length(); i++) legs.add(LegItem.fromJson(la.optJSONObject(i))); }
            JSONArray ea = p.optJSONArray("expenses");
            if (ea != null) { expenses.clear(); for (int i = 0; i < ea.length(); i++) expenses.add(ExpenseItem.fromJson(ea.optJSONObject(i))); }
            JSONArray ia = p.optJSONArray("invoices");
            if (ia != null) { invoices.clear(); for (int i = 0; i < ia.length(); i++) invoices.add(InvoiceItem.fromJson(ia.optJSONObject(i))); }
            gotoStep(2);
            host.toast("已从 JSON 导入表单（可继续编辑后提交）", false);
        } catch (Exception e) {
            host.toast("导入失败：" + e.getMessage(), true);
        }
    }

    /* ---------------- 辅助控件 ---------------- */
    private LinearLayout chainRow(Context ctx, String sym, int dotBg, int dotFg, String title, String badge, String sub, boolean hasLine) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout left = new LinearLayout(ctx);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView dot = new TextView(ctx);
        dot.setText(sym);
        dot.setTextColor(dotFg);
        dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        dot.setTypeface(Typeface.DEFAULT_BOLD);
        dot.setGravity(Gravity.CENTER);
        dot.setBackground(UiKit.circleBg(ctx, dotBg, 0, 0));
        left.addView(dot, new LayoutParams(UiKit.dp(ctx, 27), UiKit.dp(ctx, 27)));
        if (hasLine) {
            View v = new View(ctx);
            v.setBackgroundColor(Models.LINE_2);
            left.addView(v, new LayoutParams(UiKit.dp(ctx, 2), UiKit.dp(ctx, 24)));
        }
        row.addView(left);

        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        LinearLayout tRow = new LinearLayout(ctx);
        tRow.setOrientation(LinearLayout.HORIZONTAL);
        tRow.setGravity(Gravity.CENTER_VERTICAL);
        tRow.addView(UiKit.text(ctx, title, 13f, Models.INK, true));
        if (badge != null) {
            TextView tg = UiKit.tag(ctx, badge, "orange");
            LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            tlp.leftMargin = UiKit.dp(ctx, 8);
            tRow.addView(tg, tlp);
        }
        body.addView(tRow);
        body.addView(UiKit.text(ctx, sub, 11.5f, Models.INK_3, false));
        LayoutParams blp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        blp.leftMargin = UiKit.dp(ctx, 12);
        row.addView(body, blp);
        return row;
    }

    private LinearLayout sectionHeaderWithTag(Context ctx, String title, String tagLabel, String colorKey) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiKit.dp(ctx, 10);
        row.setLayoutParams(lp);
        row.addView(UiKit.text(ctx, title, 14.5f, Models.INK, true));
        TextView tg = UiKit.tag(ctx, tagLabel, colorKey);
        LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = UiKit.dp(ctx, 8);
        row.addView(tg, tlp);
        return row;
    }

    private TextView fieldTitle(Context ctx, String text, boolean required) {
        TextView tv = UiKit.text(ctx, required ? (text + " *") : text, 12.5f, Models.INK_2, true);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(ctx, 12);
        lp.bottomMargin = UiKit.dp(ctx, 5);
        tv.setLayoutParams(lp);
        return tv;
    }

    private EditText formInput(Context ctx, String hint, String val) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setText(val);
        et.setHintTextColor(Models.INK_3);
        et.setTextColor(Models.INK);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        et.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE_2, 1f, 8f));
        et.setPadding(UiKit.dp(ctx, 11), UiKit.dp(ctx, 9), UiKit.dp(ctx, 11), UiKit.dp(ctx, 9));
        et.setSingleLine(true);
        // 获得焦点后把底部「上一步 / 下一步」滚进可视区，避免数字键盘把它压住
        et.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) ui.postDelayed(() -> host.ensureFooterVisible(), 320);
        });
        return et;
    }

    private TextView readonlyField(Context ctx, String val) {
        TextView tv = UiKit.text(ctx, val, 13.5f, Models.INK_2, false);
        tv.setBackground(UiKit.roundBg(ctx, Models.MUTED, Models.LINE_2, 1f, 8f));
        tv.setPadding(UiKit.dp(ctx, 11), UiKit.dp(ctx, 9), UiKit.dp(ctx, 11), UiKit.dp(ctx, 9));
        return tv;
    }

    private Spinner styledSpinner(Context ctx, List<String> items, int selIdx) {
        Spinner sp = new Spinner(ctx);
        ArrayAdapter<String> ad = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_item, items);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
        if (selIdx >= 0 && selIdx < items.size()) sp.setSelection(selIdx);
        sp.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE_2, 1f, 8f));
        sp.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 6), UiKit.dp(ctx, 8), UiKit.dp(ctx, 6));
        return sp;
    }

    private TextView datePickerField(Context ctx, String initial, String maxDate, DatePickListener cb) {
        TextView tv = UiKit.text(ctx, initial, 13f, initial.contains("-") ? Models.INK : Models.INK_3, false);
        tv.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE_2, 1f, 8f));
        tv.setPadding(UiKit.dp(ctx, 11), UiKit.dp(ctx, 9), UiKit.dp(ctx, 11), UiKit.dp(ctx, 9));
        tv.setClickable(true);
        tv.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            String cur = tv.getText().toString();
            if (cur.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
                String[] ps = cur.split("-");
                cal.set(Integer.parseInt(ps[0]), Integer.parseInt(ps[1]) - 1, Integer.parseInt(ps[2]));
            }
            DatePickerDialog dlg = new DatePickerDialog(ctx, (view, y, m, d) -> {
                String picked = String.format(Locale.CHINA, "%04d-%02d-%02d", y, m + 1, d);
                tv.setText(picked);
                tv.setTextColor(Models.INK);
                cb.onPicked(picked);
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
            if (maxDate != null) dlg.getDatePicker().setMaxDate(System.currentTimeMillis());
            dlg.show();
        });
        return tv;
    }

    private TextView errorView(Context ctx) {
        TextView tv = UiKit.text(ctx, "", 11.5f, Models.RED, false);
        tv.setVisibility(View.GONE);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(ctx, 4);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void showErr(View input, TextView errTv, String msg) {
        if (input != null) input.setBackground(UiKit.roundBg(getContext(), 0xFFFBF0EE, Models.RED, 1.2f, 8f));
        if (errTv != null) {
            errTv.setText("! " + msg);
            errTv.setVisibility(View.VISIBLE);
        }
    }

    private void clearErr(View input, TextView errTv) {
        if (input != null) input.setBackground(UiKit.roundBg(getContext(), Models.SUBTLE, Models.LINE_2, 1f, 8f));
        if (errTv != null) errTv.setVisibility(View.GONE);
    }

    private LinearLayout stepFooter(Context ctx) {
        LinearLayout foot = new LinearLayout(ctx);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.END);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(ctx, 16);
        lp.bottomMargin = UiKit.dp(ctx, 10);
        foot.setLayoutParams(lp);
        return foot;
    }

    private String joinUnique(List<String> list) {
        Set<String> set = new LinkedHashSet<>(list);
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (String s : set) {
            if (i++ > 0) sb.append("、");
            sb.append(s);
        }
        return sb.toString();
    }

    private interface DatePickListener { void onPicked(String date); }
    private interface StringConsumer { void accept(String s); }
    private interface IntConsumer { void accept(int pos); }

    private static class SimpleWatcher implements TextWatcher {
        private final StringConsumer c;
        SimpleWatcher(StringConsumer c) { this.c = c; }
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
        @Override public void afterTextChanged(Editable s) { c.accept(s.toString()); }
    }

    private static class SimpleSelect implements AdapterView.OnItemSelectedListener {
        private final IntConsumer c;
        SimpleSelect(IntConsumer c) { this.c = c; }
        @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { c.accept(position); }
        @Override public void onNothingSelected(AdapterView<?> parent) {}
    }
}
