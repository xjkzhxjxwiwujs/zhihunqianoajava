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

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.oareimbursejava.data.AppStore;
import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.ui.UiKit;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 票据识别实验室（OCR-01 独立入口）。
 *
 * <p>作用有三个：配置腾讯云密钥与云端开关；对单张发票做试识别并看结构化字段；
 * 查看最近的识别记录。识别本身复用 {@link InvoiceOcrService}，与报销向导走同一条链路，
 * 这样实验室里看到的结果就是正式流程里会得到的结果。</p>
 */
public class OcrModuleActivity extends Activity {

    private static final int REQUEST_PICK = 4201;

    private final Handler main = new Handler(Looper.getMainLooper());
    private EditText secretIdEt;
    private EditText secretKeyEt;
    private TextView cloudTv;
    private ImageView preview;
    private TextView fileNameTv;
    private TextView statusTv;
    private LinearLayout resultBox;
    private LinearLayout historyBox;
    private TextView recognizeBtn;
    private TextView verifyBtn;

    private AppStore store;
    private File pickedFile;
    private String pickedName = "";
    private InvoiceOcrService.Outcome lastOutcome;
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new AppStore(this);
        View root = build();
        setContentView(root);
        applySafeInsets(root);
        secretIdEt.setText(OcrConfig.secretId(this));
        secretKeyEt.setText(OcrConfig.secretKey(this));
        refreshCloudText();
    }

    /** 让出状态栏和挖孔，避免左上角「返回」被系统栏挡住点不到。 */
    private void applySafeInsets(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            int types = WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout();
            Insets bars = insets.getInsets(types);
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderHistory();
    }

    /* ---------------- 界面 ---------------- */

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
        back.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 10), UiKit.dp(this, 12), UiKit.dp(this, 10));
        back.setMinWidth(UiKit.dp(this, 56));
        back.setMinHeight(UiKit.dp(this, 40));
        back.setGravity(Gravity.CENTER);
        back.setClickable(true);
        back.setFocusable(true);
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

        TextView hint = UiKit.text(this,
                "发票识别走「通用票据识别高级版」：支持增值税专普票、全电发票、火车票、机票行程单、定额发票等 14 类票种，"
                        + "一页多票也能拆开。识别只做辅助，字段仍可手工修正。",
                12.5f, Models.INK_2, false);
        hint.setLineSpacing(UiKit.dp(this, 2), 1f);
        page.addView(hint);

        // 密钥
        LinearLayout keyCard = card("腾讯云密钥（只存本机）");
        secretIdEt = input("SecretId");
        secretKeyEt = input("SecretKey");
        secretKeyEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyCard.addView(labeled("SecretId", secretIdEt));
        keyCard.addView(labeled("SecretKey", secretKeyEt));
        LinearLayout keyOps = new LinearLayout(this);
        keyOps.setOrientation(LinearLayout.HORIZONTAL);
        TextView save = UiKit.btnGhost(this, "保存密钥", true);
        save.setOnClickListener(v -> saveKeys());
        keyOps.addView(save);
        cloudTv = UiKit.btnGhost(this, "云端识别：开", true);
        cloudTv.setOnClickListener(v -> {
            OcrConfig.setCloudEnabled(this, !OcrConfig.cloudEnabled(this));
            refreshCloudText();
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = UiKit.dp(this, 8);
        keyOps.addView(cloudTv, clp);
        LinearLayout.LayoutParams kolp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        kolp.topMargin = UiKit.dp(this, 10);
        keyCard.addView(keyOps, kolp);
        page.addView(keyCard, gap());

        // 文件
        LinearLayout fileCard = card("选择一张发票");
        preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setBackground(UiKit.roundBg(this, Models.MUTED, Models.LINE, 1f, 8f));
        fileCard.addView(preview, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 150)));
        fileNameTv = UiKit.text(this, "尚未选择文件。支持 jpg / png / webp / pdf（PDF 多页会一次全部识别）。",
                12f, Models.INK_3, false);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = UiKit.dp(this, 8);
        fileCard.addView(fileNameTv, nlp);
        TextView pick = UiKit.btnGhost(this, "选择发票文件", false);
        pick.setOnClickListener(v -> pickFile());
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = UiKit.dp(this, 10);
        fileCard.addView(pick, plp);
        page.addView(fileCard, gap());

        // 动作
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        recognizeBtn = UiKit.btnPrimary(this, "开始识别", false);
        verifyBtn = UiKit.btnGhost(this, "发票验真", false);
        recognizeBtn.setOnClickListener(v -> recognize());
        verifyBtn.setOnClickListener(v -> verify());
        actions.addView(recognizeBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams vbp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        vbp.leftMargin = UiKit.dp(this, 8);
        actions.addView(verifyBtn, vbp);
        page.addView(actions, gap());

        statusTv = UiKit.text(this, "", 12.5f, Models.INK_2, false);
        page.addView(statusTv);

        resultBox = new LinearLayout(this);
        resultBox.setOrientation(LinearLayout.VERTICAL);
        page.addView(resultBox, gap());

        LinearLayout historyCard = card("最近识别记录");
        historyBox = new LinearLayout(this);
        historyBox.setOrientation(LinearLayout.VERTICAL);
        historyCard.addView(historyBox);
        page.addView(historyCard, gap());

        scroll.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private LinearLayout card(String heading) {
        LinearLayout card = UiKit.panel(this);
        card.addView(UiKit.serifHeading(this, heading, 16f));
        return card;
    }

    private LinearLayout.LayoutParams gap() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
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
        et.setBackground(UiKit.roundBg(this, Models.SUBTLE, Models.LINE, 1f, 8f));
        et.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 10), UiKit.dp(this, 12), UiKit.dp(this, 10));
        return et;
    }

    private LinearLayout labeled(String label, View field) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView lab = UiKit.text(this, label, 12f, Models.INK_2, true);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = UiKit.dp(this, 10);
        llp.bottomMargin = UiKit.dp(this, 4);
        box.addView(lab, llp);
        box.addView(field, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private void refreshCloudText() {
        boolean on = OcrConfig.cloudEnabled(this);
        cloudTv.setText(on ? "云端识别：开" : "云端识别：关");
        cloudTv.setTextColor(on ? Models.PRIMARY : Models.INK_3);
    }

    private void saveKeys() {
        OcrConfig.save(this, secretIdEt.getText().toString(), secretKeyEt.getText().toString());
        boolean ready = OcrConfig.ready(this);
        statusTv.setTextColor(ready ? Models.GREEN : Models.ORANGE);
        statusTv.setText(ready ? "密钥已保存在本机，可直接开始识别。"
                : "SecretId / SecretKey 还没填全，识别会转为手工填写。");
    }

    /* ---------------- 选文件：先落盘，再预览 ---------------- */

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "application/pdf"});
        try {
            startActivityForResult(intent, REQUEST_PICK);
        } catch (Exception e) {
            setStatus("当前设备没有文件选择器", Models.RED);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_PICK || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        setStatus("正在保存附件…", Models.INK_2);
        final String name = resolveName(uri);
        new Thread(() -> {
            try {
                File saved = InvoiceOcrService.persistAttachment(this, uri, name);
                main.post(() -> {
                    pickedFile = saved;
                    pickedName = name;
                    lastOutcome = null;
                    fileNameTv.setText(name + " · " + InvoiceOcrService.prettySize(saved.length())
                            + "\n已保存到应用目录，可直接开始识别。");
                    resultBox.removeAllViews();
                    showPreview(saved);
                    setStatus("附件就绪，点「开始识别」。", Models.INK_2);
                });
            } catch (Exception e) {
                main.post(() -> setStatus("读取附件失败：" + e.getMessage(), Models.RED));
            }
        }).start();
    }

    private void showPreview(File file) {
        if (file.getName().toLowerCase(Locale.US).endsWith(".pdf")) {
            preview.setImageDrawable(null);
            return;
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        int sample = 1;
        int longEdge = Math.max(bounds.outWidth, bounds.outHeight);
        while (longEdge / sample > 1200) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        if (bmp != null) preview.setImageBitmap(bmp);
    }

    private String resolveName(Uri uri) {
        try (android.database.Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String n = c.getString(idx);
                    if (n != null && !n.isEmpty()) return n;
                }
            }
        } catch (Exception ignored) {
        }
        return "发票附件";
    }

    /* ---------------- 识别 / 验真 ---------------- */

    private void recognize() {
        if (busy) return;
        if (pickedFile == null) {
            setStatus("请先选择一张发票文件", Models.ORANGE);
            return;
        }
        if (!OcrConfig.ready(this)) {
            setStatus("请先填写并保存 SecretId / SecretKey", Models.ORANGE);
            return;
        }
        if (!OcrConfig.cloudEnabled(this)) {
            setStatus("云端识别已关闭，打开开关后再试", Models.ORANGE);
            return;
        }
        busy = true;
        setButtonsEnabled(false);
        setStatus("正在识别…", Models.INK_2);
        resultBox.removeAllViews();
        new Thread(() -> {
            InvoiceOcrService.Outcome out = InvoiceOcrService.recognizeFile(this, pickedFile);
            Models.OcrRecord rec = new Models.OcrRecord();
            rec.fileName = pickedName;
            rec.provider = out.provider;
            rec.status = out.ok() ? "SUCCESS" : "FAILED";
            rec.durationMs = out.costMs;
            rec.requestId = out.requestId;
            rec.message = out.summary();
            if (out.ok()) {
                rec.invoiceNo = out.first().number;
                rec.typeLabel = out.first().typeLabel;
            }
            store.addOcrRecord(rec);
            main.post(() -> {
                busy = false;
                setButtonsEnabled(true);
                lastOutcome = out;
                showOutcome(out);
                renderHistory();
            });
        }).start();
    }

    private void showOutcome(InvoiceOcrService.Outcome out) {
        if (!out.ok()) {
            setStatus(out.error == null ? "未识别到票据" : out.error, Models.RED);
            return;
        }
        setStatus("识别完成：" + out.drafts.size() + " 张 · 耗时 " + out.costMs + "ms · " + out.provider,
                Models.GREEN);
        resultBox.removeAllViews();
        for (int i = 0; i < out.drafts.size(); i++) {
            InvoiceDraft d = out.drafts.get(i);
            LinearLayout card = card("第 " + (i + 1) + " 张 · " + (d.typeLabel.isEmpty() ? d.subType : d.typeLabel));
            card.addView(fieldLine("发票号码", d.number));
            card.addView(fieldLine("发票代码", d.code));
            card.addView(fieldLine("开票日期", d.issueDate));
            card.addView(fieldLine("校验码后6位", d.checkCode));
            card.addView(fieldLine("价税合计", d.total == null ? "" : "¥" + InvoiceDraft.money(d.total)));
            card.addView(fieldLine("税额", d.tax == null ? "" : "¥" + InvoiceDraft.money(d.tax)));
            card.addView(fieldLine("不含税金额", d.pretax == null ? "" : "¥" + InvoiceDraft.money(d.pretax)));
            card.addView(fieldLine("销售方", d.seller));
            card.addView(fieldLine("销售方税号", d.sellerTaxNo));
            card.addView(fieldLine("购买方", d.buyer));
            InvoiceQrParser.QrResult qr = InvoiceQrParser.parse(d.qrRaw);
            card.addView(fieldLine("票面二维码", qr.valid ? qr.summary() : (d.qrRaw.isEmpty() ? "票面无二维码" : "二维码无法解析")));
            resultBox.addView(card, gap());
        }
    }

    private void verify() {
        if (busy) return;
        if (lastOutcome == null || !lastOutcome.ok()) {
            setStatus("请先识别发票，再点验真", Models.ORANGE);
            return;
        }
        if (!OcrConfig.ready(this)) {
            setStatus("请先填写并保存 SecretId / SecretKey", Models.ORANGE);
            return;
        }
        final List<InvoiceDraft> drafts = new ArrayList<>(lastOutcome.drafts);
        busy = true;
        setButtonsEnabled(false);
        setStatus(drafts.size() > 1 ? "正在向税局逐张查验…" : "正在向税局查验…", Models.INK_2);
        new Thread(() -> {
            List<VerifyItem> items = new ArrayList<>();
            int passCount = 0;
            int failCount = 0;
            int skipCount = 0;
            for (int i = 0; i < drafts.size(); i++) {
                final int index = i + 1;
                final int total = drafts.size();
                InvoiceDraft d = drafts.get(i);
                main.post(() -> setStatus("正在向税局查验第 " + index + " / " + total + " 张…", Models.INK_2));
                VerifyItem item = verifyOne(d, index);
                items.add(item);
                if (item.skipped) skipCount++;
                else if (item.result.pass) passCount++;
                else failCount++;
            }
            final int passed = passCount;
            final int failed = failCount;
            final int skipped = skipCount;
            main.post(() -> {
                busy = false;
                setButtonsEnabled(true);
                for (VerifyItem item : items) {
                    resultBox.addView(verifyCard(item), gap());
                }
                setStatus(verifySummary(drafts.size(), passed, failed, skipped),
                        failed == 0 && skipped == 0 ? Models.GREEN : Models.RED);
            });
        }).start();
    }

    private VerifyItem verifyOne(InvoiceDraft d, int index) {
        VerifyItem item = new VerifyItem();
        item.index = index;
        item.draft = d;
        if (d.number == null || d.number.trim().isEmpty()) {
            item.skipped = true;
            item.result = new TencentOcrClient.VerifyResult(false, "识别结果里没有发票号码，无法验真", "", "");
            return item;
        }
        if (d.issueDate == null || d.issueDate.trim().isEmpty()) {
            item.skipped = true;
            item.result = new TencentOcrClient.VerifyResult(false, "识别结果里没有开票日期，无法验真", "", "");
            return item;
        }
        try {
            boolean fullElec = d.number.trim().length() == 20
                    && (d.code == null || d.code.trim().isEmpty());
            Double amountParam = TencentOcrClient.verifyAmountParam(d.total, d.pretax, d.typeLabel, fullElec);
            item.result = TencentOcrClient.verifyInvoice(OcrConfig.secretId(this), OcrConfig.secretKey(this),
                    d.code, d.number, d.issueDate, d.checkCode, amountParam);
        } catch (Exception e) {
            item.result = new TencentOcrClient.VerifyResult(false,
                    e.getMessage() == null ? "验真失败" : e.getMessage(), "", "");
        }
        return item;
    }

    private LinearLayout verifyCard(VerifyItem item) {
        TencentOcrClient.VerifyResult result = item.result;
        String heading;
        if (item.skipped) heading = "第 " + item.index + " 张 · 无法验真";
        else heading = "第 " + item.index + " 张 · " + (result.pass ? "验真通过" : "验真未通过");
        LinearLayout card = card(heading);
        card.addView(fieldLine("发票号码", item.draft.number));
        card.addView(fieldLine("结论", result.message));
        card.addView(fieldLine("票种", result.typeLabel));
        card.addView(fieldLine("销售方", result.seller));
        if (result.buyer != null && !result.buyer.isEmpty()) {
            card.addView(fieldLine("购买方", result.buyer));
        }
        return card;
    }

    private String verifySummary(int total, int passed, int failed, int skipped) {
        if (total == 1 && passed == 1) return "税局查验一致";
        if (total == 1 && failed == 1) return "查验未通过";
        if (total == 1 && skipped == 1) return "这张发票缺少票号或开票日期，无法验真";
        StringBuilder sb = new StringBuilder("验真完成：共 ").append(total).append(" 张");
        sb.append("，通过 ").append(passed).append(" 张");
        if (failed > 0) sb.append("，未通过 ").append(failed).append(" 张");
        if (skipped > 0) sb.append("，无法验真 ").append(skipped).append(" 张");
        return sb.toString();
    }

    private static final class VerifyItem {
        int index;
        InvoiceDraft draft;
        TencentOcrClient.VerifyResult result;
        boolean skipped;
    }

    private void renderHistory() {
        if (historyBox == null) return;
        historyBox.removeAllViews();
        List<Models.OcrRecord> records = store.readOcrRecords();
        if (records.isEmpty()) {
            historyBox.addView(UiKit.text(this, "还没有识别记录。识别一次后这里会留痕，便于排查。",
                    12.5f, Models.INK_3, false));
            return;
        }
        int limit = Math.min(records.size(), 10);
        for (int i = 0; i < limit; i++) {
            Models.OcrRecord r = records.get(i);
            boolean ok = "SUCCESS".equals(r.status);
            String line = r.createdAt + " · " + (r.fileName.isEmpty() ? "发票" : r.fileName)
                    + "\n" + (ok ? "成功" : "失败") + " · " + r.durationMs + "ms"
                    + (r.invoiceNo.isEmpty() ? "" : " · " + r.invoiceNo)
                    + (r.typeLabel.isEmpty() ? "" : " · " + r.typeLabel)
                    + (r.message.isEmpty() ? "" : "\n" + r.message);
            TextView tv = UiKit.text(this, line, 12f, ok ? Models.INK_2 : Models.RED, false);
            tv.setLineSpacing(UiKit.dp(this, 2), 1f);
            tv.setPadding(0, UiKit.dp(this, 7), 0, UiKit.dp(this, 7));
            historyBox.addView(tv);
            if (i < limit - 1) historyBox.addView(UiKit.divider(this));
        }
        if (records.size() > limit) {
            historyBox.addView(UiKit.text(this, "只显示最近 " + limit + " 条", 11.5f, Models.INK_3, false));
        }
    }

    private TextView fieldLine(String label, String value) {
        String shown = value == null || value.isEmpty() ? "未识别" : value;
        int color = value == null || value.isEmpty() ? Models.INK_3 : Models.INK;
        TextView tv = UiKit.text(this, label + "  " + shown, 13f, color, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(this, 7);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void setButtonsEnabled(boolean enabled) {
        if (recognizeBtn != null) {
            recognizeBtn.setEnabled(enabled);
            recognizeBtn.setAlpha(enabled ? 1f : 0.5f);
        }
        if (verifyBtn != null) {
            verifyBtn.setEnabled(enabled);
            verifyBtn.setAlpha(enabled ? 1f : 0.5f);
        }
    }

    private void setStatus(String text, int color) {
        if (statusTv == null) return;
        statusTv.setTextColor(color);
        statusTv.setText(text);
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
