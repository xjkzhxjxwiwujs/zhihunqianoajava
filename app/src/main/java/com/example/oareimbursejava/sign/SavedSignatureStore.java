package com.example.oareimbursejava.sign;

import android.content.Context;
import android.content.SharedPreferences;

/** 按登录账号保存一份可重复使用的签名。 */
public final class SavedSignatureStore {

    private static final String PREFS = "oa_reimburse_java_prefs";
    private static final String KEY_PREFIX = "zhx_saved_sign_";

    private SavedSignatureStore() {}

    public static void save(Context ctx, String username, String pngBase64) {
        if (username == null || username.trim().isEmpty()) return;
        if (!SignatureCodec.hasImage(pngBase64)) return;
        prefs(ctx).edit().putString(KEY_PREFIX + username, pngBase64).apply();
    }

    public static String load(Context ctx, String username) {
        if (username == null || username.trim().isEmpty()) return "";
        String raw = prefs(ctx).getString(KEY_PREFIX + username, "");
        return SignatureCodec.hasImage(raw) ? raw : "";
    }

    public static boolean hasSaved(Context ctx, String username) {
        return !load(ctx, username).isEmpty();
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
