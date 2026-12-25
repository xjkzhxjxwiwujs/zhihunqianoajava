package com.example.oareimbursejava.ocr;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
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
import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.ui.UiKit;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * 腾讯云 OCR 独立模块。界面沿用报销 App 的纸底与墨绿卡片，
 * 不进入侧栏、工作台和报销向导。
 */
public class OcrModuleActivity extends Activity {

    private static final int REQUEST_PICK = 4201;
    private static final String PREFS = "tencent_ocr_lab";

    private final Handler main = new Handler(Looper.getMainLooper());
    private EditText secretIdEt;
    private EditText secretKeyEt;
    private ImageView preview;
    private TextView fileNameTv;
    private TextView statusTv;
    private LinearLayout resultBox;
    private TextView generalBtn;
    private TextView tableBtn;

    private byte[] fileBytes;
    private boolean pdf;
    private boolean busy;
    private boolean destroyed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(build());
        android.content.SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        secretIdEt.setText(sp.getString("secretId", ""));
        secretKeyEt.setText(sp.getString("secretKey", ""));
    }

    private View build() {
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
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        top.addView(back);
        TextView title = UiKit.serifHeading(this, "票据识别", 18f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = UiKit.dp(this, 6);
        top.addView(title, tlp);
        root.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 56)));
        root.addView(UiKit.divider(this));

        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 16), UiKit.dp(this, 16), UiKit.dp(this, 28));

        TextView hint = UiKit.text(this, "独立模块，尚未接入报销单。通用文字识别适合发票拍照，表格识别适合费用明细表。", 12.5f, Models.INK_2, false);
        hint.setLineSpacing(UiKit.dp(this, 2), 1f);
        page.addView(hint);

        LinearLayout keyCard = card("腾讯云密钥");
        secretIdEt = input("SecretId");
        secretKeyEt = input("SecretKey");
        secretKeyEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyCard.addView(labeled("SecretId", secretIdEt));
        keyCard.addView(labeled("SecretKey", secretKeyEt));
        TextView save = UiKit.btnGhost(this, "保存到本机", true);
        save.setOnClickListener(v -> saveKeys());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = UiKit.dp(this, 8);
        keyCard.addView(save, slp);
        page.addView(keyCard, gap());

        LinearLayout fileCard = card("票据图片");
        preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setBackground(UiKit.roundBg(this, Models.MUTED, Models.LINE, 1f, 8f));
        fileCard.addView(preview, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 160)));
        fileNameTv = UiKit.text(this, "尚未选择文件。支持 jpg、png、bmp、单页 pdf。", 12f, Models.INK_3, false);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = UiKit.dp(this, 8);
        fileCard.addView(fileNameTv, nlp);
        TextView pick = UiKit.btnGhost(this, "选择图片或 PDF", false);
        pick.setOnClickListener(v -> pickFile());
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = UiKit.dp(this, 10);
        fileCard.addView(pick, plp);
        page.addView(fileCard, gap());

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        generalBtn = UiKit.btnPrimary(this, "通用文字识别", false);
        tableBtn = UiKit.btnGhost(this, "表格识别", false);
        generalBtn.setOnClickListener(v -> run(TencentOcrClient.ACTION_GENERAL));
        tableBtn.setOnClickListener(v -> run(TencentOcrClient.ACTION_TABLE));
        actions.addView(generalBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams tbp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tbp.leftMargin = UiKit.dp(this, 8);
        actions.addView(tableBtn, tbp);
        page.addView(actions, gap());

        statusTv = UiKit.text(this, "", 12.5f, Models.INK_2, false);
        page.addView(statusTv);

        resultBox = new LinearLayout(this);
        resultBox.setOrientation(LinearLayout.VERTICAL);
        page.addView(resultBox, gap());

        scroll.addView(page, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private LinearLayout card(String heading) {
        LinearLayout card = UiKit.panel(this);
        TextView h = UiKit.serifHeading(this, heading, 16f);
        card.addView(h);
        return card;
    }

    private LinearLayout.LayoutParams gap() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(this, 12);
        return lp;
    }

    private EditText input(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(Models.INK_3);
        et.setTextColor(Models.INK);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        et.setSingleLine(true);
        et.setBackground(UiKit.roundBg(this, Models.SUBTLE, Models.LINE_2, 1f, 8f));
        et.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 10), UiKit.dp(this, 12), UiKit.dp(this, 10));
        return et;
    }

    private LinearLayout labeled(String label, View field) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView lab = UiKit.text(this, label, 12f, Models.INK_2, true);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = UiKit.dp(this, 10);
        llp.bottomMargin = UiKit.dp(this, 4);
        box.addView(lab, llp);
        box.addView(field, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private void saveKeys() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString("secretId", secretIdEt.getText().toString().trim())
                .putString("secretKey", secretKeyEt.getText().toString().trim())
                .apply();
        statusTv.setTextColor(Models.GREEN);
        statusTv.setText("密钥已保存在本机，不会写入报销数据。");
    }

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "application/pdf"});
        startActivityForResult(intent, REQUEST_PICK);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_PICK || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        statusTv.setTextColor(Models.INK_2);
        statusTv.setText("正在读取文件…");
        AppExecutors.io(() -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IllegalStateException("无法读取文件");
                ByteArrayOutputStream raw = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) >= 0) raw.write(buf, 0, n);
                byte[] bytes = raw.toByteArray();
                boolean isPdf = looksLikePdf(bytes);
                byte[] payload = isPdf ? bytes : compressJpeg(bytes);
                Bitmap previewBmp = isPdf ? null : decodePreview(payload);
                AppExecutors.main(() -> {
                    if (destroyed) {
                        if (previewBmp != null) previewBmp.recycle();
                        return;
                    }
                    pdf = isPdf;
                    fileBytes = payload;
                    fileNameTv.setText(isPdf ? "已选择 PDF，将识别第 1 页" : "已选择图片，约 " + (payload.length / 1024) + " KB");
                    recyclePreview();
                    if (isPdf) preview.setImageDrawable(null);
                    else preview.setImageBitmap(previewBmp);
                    statusTv.setText("");
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "读取失败" : e.getMessage();
                AppExecutors.main(() -> {
                    if (destroyed) return;
                    fileBytes = null;
                    statusTv.setTextColor(Models.RED);
                    statusTv.setText(msg);
                });
            }
        });
    }

    private void run(String action) {
        if (busy) return;
        String id = secretIdEt.getText().toString().trim();
        String key = secretKeyEt.getText().toString().trim();
        if (id.isEmpty() || key.isEmpty()) {
            statusTv.setTextColor(Models.ORANGE);
            statusTv.setText("请先填写 SecretId 和 SecretKey。");
            return;
        }
        if (fileBytes == null || fileBytes.length == 0) {
            statusTv.setTextColor(Models.ORANGE);
            statusTv.setText("请先选择票据图片或 PDF。");
            return;
        }
        if (fileBytes.length > 7 * 1024 * 1024) {
            statusTv.setTextColor(Models.RED);
            statusTv.setText("文件过大。Base64 后需小于 10MB，请换一张较小的图片。");
            return;
        }
        busy = true;
        setButtonsEnabled(false);
        statusTv.setTextColor(Models.INK_2);
        statusTv.setText(TencentOcrClient.ACTION_TABLE.equals(action) ? "正在调用表格识别…" : "正在调用通用文字识别…");
        resultBox.removeAllViews();
        final byte[] payload = fileBytes;
        final boolean isPdf = pdf;
        AppExecutors.io(() -> {
            try {
                TencentOcrClient.Result result = TencentOcrClient.ACTION_TABLE.equals(action)
                        ? TencentOcrClient.recognizeTable(id, key, payload, isPdf)
                        : TencentOcrClient.recognizeGeneral(id, key, payload, isPdf);
                AppExecutors.main(() -> {
                    if (!destroyed) showResult(result);
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "识别失败" : e.getMessage();
                AppExecutors.main(() -> {
                    if (destroyed) return;
                    busy = false;
                    setButtonsEnabled(true);
                    statusTv.setTextColor(Models.RED);
                    statusTv.setText(msg);
                });
            }
        });
    }

    private void showResult(TencentOcrClient.Result result) {
        busy = false;
        setButtonsEnabled(true);
        statusTv.setTextColor(Models.GREEN);
        statusTv.setText("识别完成，共 " + result.lines.size() + " 条。结果只显示在本页。");
        resultBox.removeAllViews();

        LinearLayout guess = card("规则提取（未写入报销单）");
        guess.addView(fieldLine("发票号码", result.invoiceNo));
        guess.addView(fieldLine("发票代码", result.invoiceCode));
        guess.addView(fieldLine("金额", result.amount));
        guess.addView(fieldLine("开票日期", result.issueDate));
        resultBox.addView(guess);

        LinearLayout lines = card(TencentOcrClient.ACTION_TABLE.equals(result.action) ? "表格单元格" : "识别文本");
        if (result.lines.isEmpty()) {
            lines.addView(UiKit.text(this, "没有识别到文字。", 13f, Models.INK_3, false));
        } else {
            int limit = Math.min(result.lines.size(), 80);
            for (int i = 0; i < limit; i++) {
                TencentOcrClient.Line line = result.lines.get(i);
                TextView tv = UiKit.text(this, line.text, 13f, Models.INK, false);
                tv.setPadding(0, UiKit.dp(this, 6), 0, UiKit.dp(this, 6));
                lines.addView(tv);
                if (i < limit - 1) lines.addView(UiKit.divider(this));
            }
            if (result.lines.size() > limit) {
                lines.addView(UiKit.text(this, "其余 " + (result.lines.size() - limit) + " 条已省略", 12f, Models.INK_3, false));
            }
        }
        resultBox.addView(lines, gap());
    }

    private TextView fieldLine(String label, String value) {
        String shown = value == null || value.isEmpty() ? "未识别" : value;
        int color = value == null || value.isEmpty() ? Models.INK_3 : Models.INK;
        TextView tv = UiKit.text(this, label + "  " + shown, 13.5f, color, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(this, 8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void setButtonsEnabled(boolean enabled) {
        generalBtn.setEnabled(enabled);
        tableBtn.setEnabled(enabled);
        generalBtn.setAlpha(enabled ? 1f : 0.5f);
        tableBtn.setAlpha(enabled ? 1f : 0.5f);
    }

    private static boolean looksLikePdf(byte[] bytes) {
        return bytes.length > 4 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F';
    }

    private static byte[] compressJpeg(byte[] source) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(source, 0, source.length, bounds);
        int longEdge = Math.max(bounds.outWidth, bounds.outHeight);
        int sample = 1;
        while (longEdge / sample > 1600) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bitmap = BitmapFactory.decodeByteArray(source, 0, source.length, opts);
        if (bitmap == null) return source;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out);
        bitmap.recycle();
        return out.toByteArray();
    }

    private static Bitmap decodePreview(byte[] source) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(source, 0, source.length, bounds);
        int longEdge = Math.max(bounds.outWidth, bounds.outHeight);
        int sample = 1;
        while (longEdge / sample > 960) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        return BitmapFactory.decodeByteArray(source, 0, source.length, opts);
    }

    private void recyclePreview() {
        if (preview.getDrawable() instanceof android.graphics.drawable.BitmapDrawable) {
            Bitmap old = ((android.graphics.drawable.BitmapDrawable) preview.getDrawable()).getBitmap();
            preview.setImageDrawable(null);
            if (old != null && !old.isRecycled()) old.recycle();
        } else {
            preview.setImageDrawable(null);
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        recyclePreview();
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
