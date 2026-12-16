package com.example.oareimbursejava.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.example.oareimbursejava.model.Models;

import java.util.ArrayList;
import java.util.List;

/**
 * 1:1 复刻 index.html #login 与 styles.css .login-wrap。
 */
public class LoginView extends ScrollView {

    private final Host host;
    private final EditText accountInput;
    private final EditText passwordInput;
    private final EditText captchaInput;
    private final CaptchaView captchaView;
    private final List<TextView> chipViews = new ArrayList<>();
    private final List<String> chipUsers = new ArrayList<>();

    public LoginView(Context ctx, Host host) {
        super(ctx);
        this.host = host;
        setFillViewport(true);
        setBackgroundColor(Models.BG);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        addView(root, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // 欢迎页点进后直接进入统一身份认证，不再重复校园介绍横幅

        LinearLayout right = new LinearLayout(ctx);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.CENTER_HORIZONTAL);
        right.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 22), UiKit.dp(ctx, 18), UiKit.dp(ctx, 28));

        LinearLayout card = UiKit.panel(ctx);
        card.setPadding(UiKit.dp(ctx, 24), UiKit.dp(ctx, 26), UiKit.dp(ctx, 24), UiKit.dp(ctx, 24));
        card.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE, 1f, 12f));

        card.addView(UiKit.serifHeading(ctx, "统一身份认证登录", 19.5f));
        TextView cardSub = UiKit.text(ctx, "使用校园账号登录（验证码不区分大小写），或点击下方演示账号快速填充", 12.5f, Models.INK_3, false);
        cardSub.setLineSpacing(UiKit.dp(ctx, 2), 1f);
        LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        csLp.topMargin = UiKit.dp(ctx, 5);
        csLp.bottomMargin = UiKit.dp(ctx, 10);
        card.addView(cardSub, csLp);

        // 账号
        card.addView(fieldLabel(ctx, "账号"));
        accountInput = makeInput(ctx, "校园账号（如 zhang）", InputType.TYPE_CLASS_TEXT);
        card.addView(wrapInputBox(ctx, "user", accountInput, null));

        // 密码
        card.addView(fieldLabel(ctx, "密码"));
        passwordInput = makeInput(ctx, "请输入密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        card.addView(wrapInputBox(ctx, "lock", passwordInput, null));

        // 验证码
        card.addView(fieldLabel(ctx, "验证码"));
        captchaInput = makeInput(ctx, "输入右侧验证码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        captchaInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        captchaView = new CaptchaView(ctx);
        captchaView.setOnClickListener(v -> {
            captchaView.regenerate();
            captchaInput.setText("");
        });
        card.addView(wrapInputBox(ctx, "refresh", captchaInput, captchaView));

        // 记住账号 + 密码提示
        LinearLayout rowMeta = new LinearLayout(ctx);
        rowMeta.setOrientation(LinearLayout.HORIZONTAL);
        rowMeta.setGravity(Gravity.CENTER_VERTICAL);
        CheckBox remember = new CheckBox(ctx);
        remember.setText("记住账号");
        remember.setChecked(true);
        remember.setTextColor(Models.INK_2);
        remember.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        rowMeta.addView(remember, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        rowMeta.addView(UiKit.text(ctx, "演示账号密码统一 Campus@2026", 11.5f, Models.INK_3, false));
        LinearLayout.LayoutParams rmLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        rmLp.topMargin = UiKit.dp(ctx, 10);
        rmLp.bottomMargin = UiKit.dp(ctx, 14);
        card.addView(rowMeta, rmLp);

        // 登录按钮
        TextView loginBtn = UiKit.btnPrimary(ctx, "登 录", false);
        loginBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        loginBtn.setPadding(0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 12));
        loginBtn.setOnClickListener(v -> submitLogin());
        card.addView(loginBtn, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        captchaInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                submitLogin();
                return true;
            }
            return false;
        });

        // 快速体验演示账号
        View div = UiKit.divider(ctx);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, UiKit.dp(ctx, 1)));
        divLp.topMargin = UiKit.dp(ctx, 20);
        divLp.bottomMargin = UiKit.dp(ctx, 14);
        card.addView(div, divLp);

        TextView quickTitle = UiKit.text(ctx, "快速体验（点击填充演示账号，密码自动填入，验证码请手动输入）", 12f, Models.INK_3, false);
        card.addView(quickTitle);

        // 2列流式网格展示 6 个演示角色 chip
        LinearLayout chipsGrid = new LinearLayout(ctx);
        chipsGrid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cgLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cgLp.topMargin = UiKit.dp(ctx, 10);

        List<Models.DemoAccount> demos = Models.DEMO_ACCOUNTS;
        for (int i = 0; i < demos.size(); i += 2) {
            LinearLayout r = new LinearLayout(ctx);
            r.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < 2 && i + j < demos.size(); j++) {
                Models.DemoAccount acc = demos.get(i + j);
                TextView chip = UiKit.text(ctx, acc.chipLabel, 12f, Models.INK_2, false);
                chip.setGravity(Gravity.CENTER);
                chip.setBackground(UiKit.roundBg(ctx, Color.TRANSPARENT, Models.LINE_2, 1f, 18f));
                chip.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 7), UiKit.dp(ctx, 10), UiKit.dp(ctx, 7));
                chip.setClickable(true);
                chip.setOnClickListener(v -> fillDemo(acc.u));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (j == 1) clp.leftMargin = UiKit.dp(ctx, 8);
                r.addView(chip, clp);
                chipViews.add(chip);
                chipUsers.add(acc.u);
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) rlp.topMargin = UiKit.dp(ctx, 8);
            chipsGrid.addView(r, rlp);
        }
        card.addView(chipsGrid, cgLp);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        right.addView(card, cardLp);

        TextView foot = UiKit.text(ctx, "© 2026 电子信息学院 · 智慧财务试点项目 · 数据加密传输，请放心使用", 11.5f, Models.INK_3, false);
        foot.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        flp.topMargin = UiKit.dp(ctx, 18);
        right.addView(foot, flp);

        root.addView(right, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void resetCaptcha() {
        captchaView.regenerate();
        captchaInput.setText("");
    }

    public void fillDemo(String username) {
        accountInput.setText(username);
        passwordInput.setText(Models.DEMO_PASSWORD);
        captchaInput.setText("");
        captchaInput.requestFocus();
        for (int i = 0; i < chipViews.size(); i++) {
            boolean active = chipUsers.get(i).equals(username);
            TextView chip = chipViews.get(i);
            chip.setBackground(UiKit.roundBg(getContext(), active ? Models.PRIMARY : Color.TRANSPARENT, active ? Models.PRIMARY : Models.LINE_2, 1f, 18f));
            chip.setTextColor(active ? Color.WHITE : Models.INK_2);
            chip.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private void submitLogin() {
        String u = accountInput.getText().toString().trim();
        String p = passwordInput.getText().toString();
        String cap = captchaInput.getText().toString().trim();
        if (u.isEmpty() || p.isEmpty()) {
            host.toast("请输入账号和密码", true);
            return;
        }
        if (cap.isEmpty()) {
            host.toast("请输入验证码", true);
            return;
        }
        if (!captchaView.verify(cap)) {
            host.toast("验证码错误", true);
            resetCaptcha();
            return;
        }
        Models.User user = Models.MOCK_USERS.get(u);
        if (user != null && Models.DEMO_PASSWORD.equals(p)) {
            host.store().user = user;
            host.store().mockMode = true;
            host.store().loadMockData();
            host.store().saveSession();
            host.onLoginSuccess();
            host.toast("登录成功（演示模式）：" + user.realName, false);
        } else {
            host.toast("账号或密码错误", true);
            resetCaptcha();
        }
    }

    private TextView fieldLabel(Context ctx, String text) {
        TextView tv = UiKit.text(ctx, text, 13f, Models.INK_2, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(ctx, 12);
        lp.bottomMargin = UiKit.dp(ctx, 6);
        tv.setLayoutParams(lp);
        return tv;
    }

    private EditText makeInput(Context ctx, String hint, int inputType) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(Models.INK_3);
        et.setTextColor(Models.INK);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        et.setInputType(inputType);
        et.setBackground(null);
        et.setSingleLine(true);
        et.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 10));
        return et;
    }

    private LinearLayout wrapInputBox(Context ctx, String iconName, EditText input, View trailing) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE_2, 1f, 8f));
        box.setPadding(UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, trailing != null ? 6 : 12), 0);

        ImageView ico = IconFactory.iconView(ctx, iconName, 17, Models.INK_3);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(UiKit.dp(ctx, 17), UiKit.dp(ctx, 17));
        ilp.rightMargin = UiKit.dp(ctx, 9);
        box.addView(ico, ilp);

        box.addView(input, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        if (trailing != null) {
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(UiKit.dp(ctx, 108), UiKit.dp(ctx, 38));
            tlp.leftMargin = UiKit.dp(ctx, 6);
            box.addView(trailing, tlp);
        }
        input.setOnFocusChangeListener((v, hasFocus) ->
                box.setBackground(UiKit.roundBg(ctx, hasFocus ? Models.CARD : Models.SUBTLE, hasFocus ? Models.PRIMARY : Models.LINE_2, hasFocus ? 1.5f : 1f, 8f)));
        return box;
    }
}
