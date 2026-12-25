package com.example.oareimbursejava.sign;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import java.io.ByteArrayOutputStream;

/** 手写签名与本地单据之间的 PNG 编码。 */
public final class SignatureCodec {

    private SignatureCodec() {}

    public static String toBase64(Bitmap bitmap) {
        if (bitmap == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    public static Bitmap fromBase64(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        try {
            byte[] bytes = Base64.decode(text, Base64.NO_WRAP);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean hasImage(String text) {
        if (text == null || text.trim().isEmpty()) return false;
        try {
            byte[] bytes = Base64.decode(text, Base64.NO_WRAP);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
            return opts.outWidth > 0 && opts.outHeight > 0;
        } catch (Exception e) {
            return false;
        }
    }
}
