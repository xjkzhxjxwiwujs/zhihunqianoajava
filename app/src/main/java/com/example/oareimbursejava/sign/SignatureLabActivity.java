package com.example.oareimbursejava.sign;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.ui.UiKit;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 手写签批独立测试页。不从报销向导、审批抽屉或侧栏进入。
 */
public class SignatureLabActivity extends Activity {

    private SignatureView board;
    private TextView status;
    private ImageView preview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(build());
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
        TextView title = UiKit.serifHeading(this, "手写签批", 18f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = UiKit.dp(this, 6);
        top.addView(title, tlp);
        root.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 56)));
        root.addView(UiKit.divider(this));

        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 16), UiKit.dp(this, 16), UiKit.dp(this, 28));

        TextView hint = UiKit.text(this, "独立测试页，尚未接入审批。虚拟机里按住鼠标左键滑动即可留下笔迹。", 12.5f, Models.INK_2, false);
        hint.setLineSpacing(UiKit.dp(this, 2), 1f);
        page.addView(hint);

        LinearLayout card = UiKit.panel(this);
        card.addView(UiKit.serifHeading(this, "签批画板", 16f));
        board = new SignatureView(this);
        board.setContentDescription("手写画板");
        board.setBackground(UiKit.roundBg(this, Models.SUBTLE, Models.LINE_2, 1f, 8f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 220));
        blp.topMargin = UiKit.dp(this, 12);
        card.addView(board, blp);
        board.setListener((points, empty) -> {
            status.setTextColor(Models.INK_2);
            status.setText(empty ? "画板是空的。" : "已采集 " + points + " 个采样点。");
        });

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        TextView clear = UiKit.btnGhost(this, "清空重写", false);
        TextView save = UiKit.btnPrimary(this, "导出签批凭证", false);
        save.setContentDescription("导出签批凭证");
        clear.setOnClickListener(v -> {
            board.clear();
            preview.setImageDrawable(null);
        });
        save.setOnClickListener(v -> export());
        actions.addView(clear, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.leftMargin = UiKit.dp(this, 8);
        actions.addView(save, slp);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = UiKit.dp(this, 12);
        card.addView(actions, alp);

        status = UiKit.text(this, "在画板上滑动开始签名。", 12.5f, Models.INK_2, false);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = UiKit.dp(this, 10);
        card.addView(status, statusLp);
        page.addView(card, gap());

        LinearLayout out = UiKit.panel(this);
        out.addView(UiKit.serifHeading(this, "凭证预览", 16f));
        preview = new ImageView(this);
        preview.setContentDescription("签批预览");
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setBackground(UiKit.roundBg(this, Models.MUTED, Models.LINE, 1f, 8f));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 140));
        plp.topMargin = UiKit.dp(this, 12);
        out.addView(preview, plp);
        page.addView(out, gap());

        scroll.addView(page, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private LinearLayout.LayoutParams gap() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(this, 12);
        return lp;
    }

    private void export() {
        if (board.isEmpty() || board.getWidth() < 2 || board.getHeight() < 2) {
            status.setTextColor(Models.ORANGE);
            status.setText("请先在画板上签名。");
            return;
        }
        Bitmap bitmap = Bitmap.createBitmap(board.getWidth(), board.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.WHITE);
        canvas.drawPath(board.getSignaturePath(), board.getInk());
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (dir == null) dir = getFilesDir();
        if (!dir.exists() && !dir.mkdirs()) {
            status.setTextColor(Models.RED);
            status.setText("无法创建保存目录。");
            bitmap.recycle();
            return;
        }
        File png = new File(dir, "签批_" + stamp + ".png");
        File pdf = new File(dir, "签批凭证_" + stamp + ".pdf");
        try {
            try (FileOutputStream out = new FileOutputStream(png)) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            writeVoucher(pdf, bitmap, stamp);
            preview.setImageBitmap(bitmap);
            status.setTextColor(Models.GREEN);
            status.setText("已导出\n" + png.getAbsolutePath() + "\n" + pdf.getAbsolutePath());
        } catch (Exception e) {
            bitmap.recycle();
            status.setTextColor(Models.RED);
            status.setText(e.getMessage() == null ? "导出失败" : e.getMessage());
        }
    }

    private void writeVoucher(File pdf, Bitmap signature, String stamp) throws Exception {
        PdfDocument doc = new PdfDocument();
        PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(595, 842, 1).create();
        PdfDocument.Page page = doc.startPage(info);
        Canvas canvas = page.getCanvas();
        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setColor(Models.PRIMARY_D);
        title.setTextSize(20f);
        title.setFakeBoldText(true);
        canvas.drawText("智汇签  电子签批凭证（测试）", 40, 64, title);
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setColor(Models.INK);
        body.setTextSize(13f);
        canvas.drawText("单据：测试单，未接入报销流程", 40, 104, body);
        canvas.drawText("审批人：测试主管", 40, 128, body);
        canvas.drawText("时间：" + stamp, 40, 152, body);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(Models.LINE_2);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1f);
        RectF box = new RectF(40, 180, 420, 360);
        canvas.drawRoundRect(box, 8, 8, line);
        canvas.drawBitmap(signature, null, new RectF(48, 188, 412, 352), null);
        doc.finishPage(page);
        try (FileOutputStream out = new FileOutputStream(pdf)) {
            doc.writeTo(out);
        } finally {
            doc.close();
        }
    }
}
