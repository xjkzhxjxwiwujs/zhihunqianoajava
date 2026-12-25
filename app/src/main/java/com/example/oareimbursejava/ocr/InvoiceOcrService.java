package com.example.oareimbursejava.ocr;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 发票识别服务层：不依赖任何 Activity，可被向导页、独立实验室、以后的后端代理直接调用。
 * 职责：附件落盘 → 图像预处理（EXIF 旋正、降采样、压缩）→ 调腾讯云 → 返回结构化草稿。
 */
public final class InvoiceOcrService {

    /** 原始文件上限，超过直接拒绝，避免把内存打爆。 */
    public static final int MAX_RAW_BYTES = 24 * 1024 * 1024;
    /** 上传上限：Base64 后约 9.3MB，压线腾讯云 10MB 限制。 */
    public static final int MAX_UPLOAD_BYTES = 7 * 1024 * 1024;

    private InvoiceOcrService() {}

    /** 识别结果封装：成功带 drafts，失败带 error，两者都带耗时便于落库。 */
    public static final class Outcome {
        public final List<InvoiceDraft> drafts;
        public final String provider;
        public final String requestId;
        public final long costMs;
        public final String error;

        private Outcome(List<InvoiceDraft> drafts, String provider, String requestId, long costMs, String error) {
            this.drafts = drafts == null ? new ArrayList<InvoiceDraft>() : drafts;
            this.provider = provider == null ? "" : provider;
            this.requestId = requestId == null ? "" : requestId;
            this.costMs = costMs;
            this.error = error;
        }

        static Outcome fail(String error, long costMs) {
            return new Outcome(null, "", "", costMs, error);
        }

        public boolean ok() {
            return error == null && !drafts.isEmpty();
        }

        public InvoiceDraft first() {
            return drafts.isEmpty() ? new InvoiceDraft() : drafts.get(0);
        }

        public String summary() {
            if (!ok()) return error == null ? "未识别到票据" : error;
            InvoiceDraft d = drafts.get(0);
            return (drafts.size() > 1 ? "共 " + drafts.size() + " 张，" : "") + d.summary();
        }
    }

    /**
     * 把用户选中的附件复制到应用私有目录，返回落盘后的文件。
     * 落盘之后即使原 Uri 授权失效、进程重启，附件仍然可预览（P0-OCR-03）。
     */
    public static File persistAttachment(Context ctx, Uri uri, String displayName) throws Exception {
        byte[] bytes = readAll(ctx, uri);
        if (bytes.length == 0) throw new IllegalStateException("附件内容为空");
        if (bytes.length > MAX_RAW_BYTES) throw new IllegalStateException("附件超过 24MB，请压缩后再上传");
        File dir = new File(ctx.getFilesDir(), "invoices");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("无法创建附件目录");
        String ext = isPdf(bytes) ? ".pdf" : guessImageExt(displayName, bytes);
        File out = new File(dir, "inv_" + System.currentTimeMillis() + ext);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(bytes);
            fos.flush();
        }
        return out;
    }

    /** 识别已落盘的附件。 */
    public static Outcome recognizeFile(Context ctx, File file) {
        long start = System.currentTimeMillis();
        String secretId = OcrConfig.secretId(ctx);
        String secretKey = OcrConfig.secretKey(ctx);
        if (secretId.isEmpty() || secretKey.isEmpty()) {
            return Outcome.fail("未配置腾讯云 SecretId / SecretKey，已转为手工填写", System.currentTimeMillis() - start);
        }
        if (!OcrConfig.cloudEnabled(ctx)) {
            return Outcome.fail("已关闭云端识别，请手工填写", System.currentTimeMillis() - start);
        }
        byte[] raw;
        try {
            raw = readFile(file);
        } catch (Exception e) {
            return Outcome.fail("读取附件失败：" + describe(e), System.currentTimeMillis() - start);
        }
        boolean pdf = isPdf(raw);
        byte[] payload = pdf ? raw : prepareImage(raw);
        if (payload == null || payload.length == 0) {
            return Outcome.fail("图片解码失败，请换一张图片", System.currentTimeMillis() - start);
        }
        if (payload.length > MAX_UPLOAD_BYTES) {
            return Outcome.fail("图片过大（" + (payload.length / 1024) + "KB），请压缩后重试", System.currentTimeMillis() - start);
        }
        try {
            TencentOcrClient.InvoiceResult result =
                    TencentOcrClient.recognizeMixed(secretId, secretKey, payload, pdf);
            long cost = System.currentTimeMillis() - start;
            if (result.drafts.isEmpty()) {
                return Outcome.fail("没有识别到票据内容，请确认为发票/票据图片", cost);
            }
            for (InvoiceDraft d : result.drafts) d.source = "OCR";
            return new Outcome(result.drafts, result.provider(), result.requestId, cost, null);
        } catch (Exception e) {
            return Outcome.fail(describe(e), System.currentTimeMillis() - start);
        }
    }

    /** 识别一个 Uri：先落盘再识别，返回的文件路径通过 Outcome 之外的方式回传。 */
    public static File persistAndRecognize(Context ctx, Uri uri, String displayName, OutcomeHolder holder) {
        File saved;
        try {
            saved = persistAttachment(ctx, uri, displayName);
        } catch (Exception e) {
            holder.outcome = Outcome.fail(describe(e), 0);
            return null;
        }
        holder.outcome = recognizeFile(ctx, saved);
        return saved;
    }

    /** 便于一次性拿到「文件 + 结果」的小容器。 */
    public static final class OutcomeHolder {
        public Outcome outcome;
        public File file;
    }

    /* ---------------- 图像预处理（P3-OCR-15） ---------------- */

    /**
     * 按 EXIF 方向旋正 + 长边压到 2000px + JPEG 88 压缩。
     * 手机横拍发票时 EXIF orientation 为 6/8，不处理会让 OCR 整页识别失败。
     */
    public static byte[] prepareImage(byte[] source) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(source, 0, source.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        int longEdge = Math.max(bounds.outWidth, bounds.outHeight);
        int sample = 1;
        while (longEdge / sample > 2000) sample *= 2;

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bitmap;
        try {
            bitmap = BitmapFactory.decodeByteArray(source, 0, source.length, opts);
        } catch (OutOfMemoryError e) {
            return null;
        }
        if (bitmap == null) return null;

        int orientation = readOrientation(source);
        Matrix matrix = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90: matrix.postRotate(90f); break;
            case ExifInterface.ORIENTATION_ROTATE_180: matrix.postRotate(180f); break;
            case ExifInterface.ORIENTATION_ROTATE_270: matrix.postRotate(270f); break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: matrix.postScale(-1f, 1f); break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: matrix.postScale(1f, -1f); break;
            default: break;
        }
        Bitmap rotated = bitmap;
        if (!matrix.isIdentity()) {
            try {
                rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            } catch (OutOfMemoryError e) {
                rotated = bitmap;
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        rotated.compress(Bitmap.CompressFormat.JPEG, 88, out);
        if (rotated != bitmap) rotated.recycle();
        bitmap.recycle();
        return out.toByteArray();
    }

    private static int readOrientation(byte[] source) {
        try (ByteArrayInputStream in = new ByteArrayInputStream(source)) {
            ExifInterface exif = new ExifInterface(in);
            return exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (Exception e) {
            return ExifInterface.ORIENTATION_NORMAL;
        }
    }

    /* ---------------- 通用工具 ---------------- */

    public static boolean isPdf(byte[] bytes) {
        return bytes != null && bytes.length > 4
                && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F';
    }

    public static String mimeOf(byte[] bytes) {
        return isPdf(bytes) ? "application/pdf" : "image/jpeg";
    }

    public static String prettySize(long bytes) {
        if (bytes >= 1024 * 1024) return String.format(Locale.CHINA, "%.1fMB", bytes / 1048576.0);
        return (bytes / 1024) + "KB";
    }

    private static String guessImageExt(String name, byte[] bytes) {
        String lower = name == null ? "" : name.toLowerCase(Locale.US);
        if (lower.endsWith(".png")) return ".png";
        if (lower.endsWith(".webp")) return ".webp";
        if (bytes.length > 8 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P') return ".png";
        return ".jpg";
    }

    private static String describe(Exception e) {
        if (e == null) return "未知错误";
        String m = e.getMessage();
        return (m == null || m.trim().isEmpty()) ? e.getClass().getSimpleName() : m;
    }

    public static byte[] readAll(Context ctx, Uri uri) throws Exception {
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IllegalStateException("无法打开附件");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            long total = 0;
            while ((n = in.read(buf)) >= 0) {
                total += n;
                if (total > MAX_RAW_BYTES) throw new IllegalStateException("附件超过 24MB，请压缩后再上传");
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        }
    }

    public static byte[] readFile(File file) throws Exception {
        if (file == null || !file.exists()) throw new IllegalStateException("附件不存在或已被清理");
        if (file.length() > MAX_RAW_BYTES) throw new IllegalStateException("附件超过 24MB");
        try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) >= 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        }
    }
}
