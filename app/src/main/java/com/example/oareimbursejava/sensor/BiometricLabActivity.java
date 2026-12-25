package com.example.oareimbursejava.sensor;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.ui.UiKit;

import java.util.concurrent.Executor;

/**
 * 指纹 / 人脸核验独立测试页。使用系统 BiometricPrompt，不接入报销提交或审批。
 */
public class BiometricLabActivity extends Activity {

    private TextView status;
    private TextView result;
    private CancellationSignal signal;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(build());
        refreshCapability();
    }

    @Override
    protected void onDestroy() {
        if (signal != null) signal.cancel();
        super.onDestroy();
    }

    private LinearLayout build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Models.BG);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(Models.CARD);
        top.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 8), UiKit.dp(this, 12), UiKit.dp(this, 8));
        TextView back = UiKit.text(this, "返回", 14f, Models.PRIMARY, true);
        back.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 8), UiKit.dp(this, 8), UiKit.dp(this, 8));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        TextView title = UiKit.serifHeading(this, "生物识别", 18f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = UiKit.dp(this, 6);
        top.addView(title, tlp);
        root.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 56)));
        root.addView(UiKit.divider(this));

        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 16), UiKit.dp(this, 16), UiKit.dp(this, 28));

        TextView hint = UiKit.text(this, "独立测试页，尚未接入报销。系统弹出的是指纹或人脸，取决于这台设备已经录入的生物特征。", 12.5f, Models.INK_2, false);
        hint.setLineSpacing(UiKit.dp(this, 2), 1f);
        page.addView(hint);

        LinearLayout card = UiKit.panel(this);
        card.addView(UiKit.serifHeading(this, "设备能力", 16f));
        status = UiKit.text(this, "", 13.5f, Models.INK, false);
        status.setLineSpacing(UiKit.dp(this, 3), 1f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = UiKit.dp(this, 10);
        card.addView(status, slp);
        page.addView(card, gap());

        TextView start = UiKit.btnPrimary(this, "开始指纹 / 人脸核验", false);
        start.setContentDescription("开始核验");
        start.setOnClickListener(v -> authenticate());
        page.addView(start, gap());

        LinearLayout out = UiKit.panel(this);
        out.addView(UiKit.serifHeading(this, "核验结果", 16f));
        result = UiKit.text(this, "尚未核验。", 13.5f, Models.INK_2, false);
        result.setLineSpacing(UiKit.dp(this, 3), 1f);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = UiKit.dp(this, 10);
        out.addView(result, rlp);
        page.addView(out, gap());

        TextView note = UiKit.text(this, "虚拟机需要先在扩展控件里录入一枚指纹。弹出系统框后，可用 adb emu finger touch 1 模拟按下。鼠标不能触发指纹。", 12f, Models.INK_3, false);
        note.setLineSpacing(UiKit.dp(this, 2), 1f);
        page.addView(note, gap());

        scroll.addView(page, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private LinearLayout.LayoutParams gap() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(this, 12);
        return lp;
    }

    private void refreshCapability() {
        PackageManager pm = getPackageManager();
        boolean finger = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT);
        boolean face = pm.hasSystemFeature(PackageManager.FEATURE_FACE);
        StringBuilder sb = new StringBuilder();
        sb.append("系统版本 API ").append(Build.VERSION.SDK_INT).append("\n");
        sb.append("指纹硬件：").append(finger ? "有" : "无").append("\n");
        sb.append("人脸硬件：").append(face ? "有" : "无").append("\n");
        if (Build.VERSION.SDK_INT < 28) {
            sb.append("BiometricPrompt 需要 Android 9 及以上。");
            status.setText(sb.toString());
            return;
        }
        BiometricManager manager = getSystemService(BiometricManager.class);
        int code = canAuthenticate(manager);
        sb.append("可用性：").append(canAuthenticateText(code));
        status.setText(sb.toString());
    }

    private int canAuthenticate(BiometricManager manager) {
        if (manager == null) return BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE;
        if (Build.VERSION.SDK_INT >= 30) {
            return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK);
        }
        return manager.canAuthenticate();
    }

    private void authenticate() {
        if (Build.VERSION.SDK_INT < 28) {
            result.setTextColor(Models.ORANGE);
            result.setText("当前系统没有 BiometricPrompt。");
            return;
        }
        if (signal != null) signal.cancel();
        signal = new CancellationSignal();
        Executor executor = getMainExecutor();
        BiometricPrompt.Builder builder = new BiometricPrompt.Builder(this)
                .setTitle("智汇签身份核验")
                .setSubtitle("测试页，不写入报销单")
                .setDescription("请使用已录入的指纹或人脸")
                .setNegativeButton("取消", executor, (dialog, which) -> {
                    result.setTextColor(Models.INK_2);
                    result.setText("已取消。");
                });
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK);
        }
        result.setTextColor(Models.INK_2);
        result.setText("正在等待系统核验…");
        builder.build().authenticate(signal, executor, new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult authResult) {
                String kind = "生物特征";
                if (Build.VERSION.SDK_INT >= 30) {
                    int type = authResult.getAuthenticationType();
                    if (type == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL) kind = "设备密码";
                }
                result.setTextColor(Models.GREEN);
                result.setText("核验通过。方式：" + kind + "。结果只显示在本页。");
            }

            @Override
            public void onAuthenticationFailed() {
                result.setTextColor(Models.ORANGE);
                result.setText("没有对上已录入的指纹或人脸，可以再试一次。");
            }

            @Override
            public void onAuthenticationError(int errorCode, CharSequence errString) {
                result.setTextColor(Models.RED);
                result.setText(errorCode + "：" + errString);
                refreshCapability();
            }
        });
    }

    private static String canAuthenticateText(int code) {
        if (code == BiometricManager.BIOMETRIC_SUCCESS) return "可以使用";
        if (code == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) return "硬件可用，但还没有录入指纹或人脸";
        if (code == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE) return "没有生物识别硬件";
        if (code == BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE) return "硬件暂时不可用";
        return "状态码 " + code;
    }
}
