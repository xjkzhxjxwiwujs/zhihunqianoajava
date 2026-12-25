package com.example.oareimbursejava.ocr;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.ui.UiKit;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 发票二维码扫描页（P1-OCR-08）。
 *
 * <p>优先调用系统相机拍照解码；相机不可用或用户改选相册时走本地图片解码。
 * 不声明 CAMERA 权限，全部通过系统 Intent 完成，避免运行时授权与权限弹窗。</p>
 *
 * <p>解码用本地 ZXing：先按原图试，再依次旋转 90/180/270 度、再做反色重试，
 * 覆盖手持拍摄的常见角度与浅色底纹发票。</p>
 */
public class QrScanActivity extends Activity {

    public static final String EXTRA_QR_RAW = "qr_raw";
    public static final String EXTRA_QR_ERROR = "qr_error";

    private static final int REQ_CAMERA = 201;
    private static final int REQ_GALLERY = 202;

    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private TextView statusTv;
    private Uri cameraUri;
    private boolean launched;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());
        // 不自动拉起相机：进来先让用户自己选「拍照 / 相册 / 粘贴文本」，
        // 避免用户刚点扫二维码就被系统相机顶走、以为只有拍照这一条路。
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Models.BG);
        root.setPadding(UiKit.dp(this, 22), UiKit.dp(this, 46), UiKit.dp(this, 22), UiKit.dp(this, 22));

        TextView title = UiKit.text(this, "扫描发票二维码", 20f, Models.INK, true);
        root.addView(title);
        TextView sub = UiKit.text(this,
                "把发票左上角的二维码放进取景框，或从相册选一张发票照片。",
                12.5f, Models.INK_3, false);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = UiKit.dp(this, 8);
        root.addView(sub, subLp);

        statusTv = UiKit.text(this, "选择一种方式：拍照扫二维码，或直接用相册里的发票照片（没有相机时可以用粘贴文本）。",
                13f, Models.INK_2, false);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = UiKit.dp(this, 22);
        root.addView(statusTv, stLp);

        TextView cameraBtn = UiKit.btnPrimary(this, "📷 拍照扫码", false);
        cameraBtn.setOnClickListener(v -> takePhoto());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = UiKit.dp(this, 18);
        root.addView(cameraBtn, cLp);

        TextView galleryBtn = UiKit.btnGhost(this, "🖼 从相册选一张发票照片", true);
        galleryBtn.setOnClickListener(v -> pickFromGallery());
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gLp.topMargin = UiKit.dp(this, 10);
        root.addView(galleryBtn, gLp);

        TextView inputBtn = UiKit.btnGhost(this, "✎ 直接粘贴二维码文本", true);
        inputBtn.setOnClickListener(v -> inputManually());
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        iLp.topMargin = UiKit.dp(this, 10);
        root.addView(inputBtn, iLp);

        TextView cancelBtn = UiKit.btnGhost(this, "取消", true, Models.INK_3, 0xFFE6E0D6);
        cancelBtn.setOnClickListener(v -> finishWithError("已取消扫码"));
        LinearLayout.LayoutParams xLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        xLp.topMargin = UiKit.dp(this, 10);
        root.addView(cancelBtn, xLp);

        return root;
    }

    /* ---------------- 拍照 ---------------- */

    private void takePhoto() {
        try {
            File dir = new File(getExternalFilesDir(null), "qr");
            if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("无法创建缓存目录");
            File photo = new File(dir, "qr_" + System.currentTimeMillis() + ".jpg");
            cameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photo);
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri);
            intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            launched = true;
            startActivityForResult(intent, REQ_CAMERA);
        } catch (ActivityNotFoundException e) {
            launched = false;
            setStatus("当前设备没有可用相机，请从相册选择发票照片。", Models.RED);
        } catch (Exception e) {
            launched = false;
            setStatus("无法打开相机（" + e.getMessage() + "），请从相册选择。", Models.RED);
        }
    }

    private void pickFromGallery() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, REQ_GALLERY);
        } catch (Exception e) {
            setStatus("当前设备没有图片选择器", Models.RED);
        }
    }

    /** 兜底：允许把二维码里的字符串直接粘进来（模拟器无相机时可用）。 */
    private void inputManually() {
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setHint("01,01,代码,号码,金额,日期,校验码,...");
        et.setTextSize(13f);
        et.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 12), UiKit.dp(this, 12), UiKit.dp(this, 12));
        new android.app.AlertDialog.Builder(this)
                .setTitle("粘贴发票二维码内容")
                .setView(et)
                .setPositiveButton("解析", (d, w) -> {
                    String raw = et.getText() == null ? "" : et.getText().toString().trim();
                    if (raw.isEmpty()) {
                        setStatus("内容为空", Models.RED);
                        return;
                    }
                    finishWithRaw(raw);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /* ---------------- 结果回调 ---------------- */

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_CAMERA) {
            if (resultCode == RESULT_OK && cameraUri != null) {
                setStatus("正在解析照片…", Models.INK_2);
                decodeUriAsync(cameraUri);
            } else if (!launched) {
                // 相机未成功启动，已给出提示
            } else {
                setStatus("没有拍照，可以从相册选一张，或再拍一次。", Models.INK_3);
            }
        } else if (requestCode == REQ_GALLERY) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                setStatus("正在解析图片…", Models.INK_2);
                decodeUriAsync(data.getData());
            } else {
                setStatus("未选择图片", Models.INK_3);
            }
        }
    }

    private void decodeUriAsync(final Uri uri) {
        pool.execute(() -> {
            String raw = null;
            String err = null;
            try {
                Bitmap bmp = loadBitmap(uri);
                if (bmp == null) err = "无法读取这张图片";
                else raw = decodeBitmap(bmp);
                if ((raw == null || raw.isEmpty()) && bmp != null) {
                    raw = decodeScaled(bmp);
                }
                if (bmp != null) bmp.recycle();
            } catch (Throwable t) {
                err = "解析图片出错：" + t.getMessage();
            }
            final String result = raw;
            final String error = err;
            ui.post(() -> {
                if (result != null && !result.isEmpty()) {
                    finishWithRaw(result);
                } else {
                    setStatus(error != null ? error
                            : "没识别到二维码。请把二维码放正、拍清楚，或换一张更清晰的照片。", Models.RED);
                }
            });
        });
    }

    private Bitmap loadBitmap(Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        int scale = 1;
        int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
        while (maxSide / scale > 2400) scale *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = scale;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(in, null, opts);
        }
    }

    /* ---------------- 本地解码 ---------------- */

    /** 原图 → 90/180/270 旋转 → 反色，逐轮重试；返回第一个能解出的文本。 */
    private String decodeBitmap(Bitmap src) {
        String hit = tryDecode(src);
        if (hit != null) return hit;
        for (int deg = 90; deg <= 270; deg += 90) {
            Matrix m = new Matrix();
            m.postRotate(deg);
            Bitmap rot = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
            hit = tryDecode(rot);
            if (rot != src) rot.recycle();
            if (hit != null) return hit;
        }
        return null;
    }

    /** 票面二维码偏小时，放大后再解一次，覆盖相册原图和截图。 */
    private String decodeScaled(Bitmap src) {
        int maxSide = Math.max(src.getWidth(), src.getHeight());
        if (maxSide <= 0 || maxSide >= 2200) return null;
        float scale = maxSide < 900 ? 3f : 2f;
        Bitmap big = Bitmap.createScaledBitmap(src,
                Math.max(1, Math.round(src.getWidth() * scale)),
                Math.max(1, Math.round(src.getHeight() * scale)), true);
        String hit = decodeBitmap(big);
        if (big != src) big.recycle();
        return hit;
    }

    private String tryDecode(Bitmap bmp) {
        if (bmp == null || bmp.getWidth() <= 0 || bmp.getHeight() <= 0) return null;
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        int[] pixels = new int[w * h];
        bmp.getPixels(pixels, 0, w, 0, 0, w, h);

        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        List<BarcodeFormat> formats = new ArrayList<>();
        formats.add(BarcodeFormat.QR_CODE);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, formats);

        int[] inverted = null;
        for (int round = 0; round < 2; round++) {
            int[] data = pixels;
            if (round == 1) {
                if (inverted == null) {
                    inverted = new int[pixels.length];
                    for (int i = 0; i < pixels.length; i++) inverted[i] = pixels[i] ^ 0x00FFFFFF;
                }
                data = inverted;
            }
            MultiFormatReader reader = new MultiFormatReader();
            try {
                Result r = reader.decode(
                        new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w, h, data))), hints);
                if (r != null && r.getText() != null && !r.getText().isEmpty()) return r.getText();
            } catch (Throwable ignored) {
                // NotFound / Format / Checksum 异常都属于"这一轮没解出"，继续下一轮
            } finally {
                reader.reset();
            }
        }
        return null;
    }

    /* ---------------- 收尾 ---------------- */

    private void setStatus(String text, int color) {
        if (statusTv == null) return;
        statusTv.setText(text);
        statusTv.setTextColor(color);
    }

    private void finishWithRaw(String raw) {
        Intent out = new Intent();
        out.putExtra(EXTRA_QR_RAW, raw);
        setResult(RESULT_OK, out);
        finish();
    }

    private void finishWithError(String msg) {
        Intent out = new Intent();
        out.putExtra(EXTRA_QR_ERROR, msg);
        setResult(RESULT_CANCELED, out);
        finish();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        pool.shutdownNow();
        super.onDestroy();
    }
}
