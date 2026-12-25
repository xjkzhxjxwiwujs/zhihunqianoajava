package com.example.oareimbursejava.ocr;

import android.content.Context;

/**
 * 腾讯云 OCR 凭据与开关，统一读写同一份 SharedPreferences。
 * 说明：课程设计把密钥保存在本机便于演示；生产环境必须由后端代理签名，
 * 客户端不持有 SecretKey（见路线文档 P2-OCR-13）。
 */
public final class OcrConfig {

    private static final String PREFS = "tencent_ocr_lab";
    private static final String KEY_ID = "secretId";
    private static final String KEY_KEY = "secretKey";
    private static final String KEY_CLOUD = "cloudEnabled";

    private OcrConfig() {}

    public static String secretId(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ID, "").trim();
    }

    public static String secretKey(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_KEY, "").trim();
    }

    public static boolean ready(Context c) {
        return !secretId(c).isEmpty() && !secretKey(c).isEmpty();
    }

    public static void save(Context c, String id, String key) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_ID, id == null ? "" : id.trim())
                .putString(KEY_KEY, key == null ? "" : key.trim())
                .apply();
    }

    public static boolean cloudEnabled(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_CLOUD, true);
    }

    public static void setCloudEnabled(Context c, boolean on) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_CLOUD, on).apply();
    }
}
