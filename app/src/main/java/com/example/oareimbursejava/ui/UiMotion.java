package com.example.oareimbursejava.ui;

import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

/**
 * 页面、抽屉、欢迎页共用的短过渡，避免开关时生硬跳变。
 */
public final class UiMotion {

    private static final DecelerateInterpolator DECEL = new DecelerateInterpolator();
    private static final AccelerateInterpolator ACCEL = new AccelerateInterpolator();

    private UiMotion() {}

    public static void fadeOut(View v, Runnable end) {
        v.animate().cancel();
        v.animate().alpha(0f).setDuration(280).setInterpolator(ACCEL).withEndAction(() -> {
            v.setVisibility(View.GONE);
            v.setAlpha(1f);
            if (end != null) end.run();
        }).start();
    }

    public static void fadeIn(View v) {
        v.animate().cancel();
        v.setAlpha(0f);
        v.setVisibility(View.VISIBLE);
        v.animate().alpha(1f).setDuration(280).setInterpolator(DECEL).start();
    }

    public static void riseIn(View v) {
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationY(UiKit.dp(v.getContext(), 18));
        v.setVisibility(View.VISIBLE);
        v.animate().alpha(1f).translationY(0f).setDuration(260).setInterpolator(DECEL).start();
    }

    public static void slideInStart(View mask, View panel) {
        mask.animate().cancel();
        panel.animate().cancel();
        mask.setAlpha(0f);
        mask.animate().alpha(1f).setDuration(220).start();
        panel.post(() -> {
            float w = panel.getWidth();
            if (w <= 0) w = UiKit.dp(panel.getContext(), 240);
            panel.setTranslationX(-w);
            panel.animate().translationX(0f).setDuration(280).setInterpolator(DECEL).start();
        });
    }

    public static void slideOutStart(View mask, View panel, Runnable end) {
        mask.animate().cancel();
        panel.animate().cancel();
        mask.animate().alpha(0f).setDuration(180).start();
        float w = panel.getWidth();
        if (w <= 0) w = UiKit.dp(panel.getContext(), 240);
        panel.animate().translationX(-w).setDuration(220).setInterpolator(ACCEL).withEndAction(() -> {
            if (end != null) end.run();
        }).start();
    }

    public static void slideInEnd(View mask, View panel) {
        mask.animate().cancel();
        panel.animate().cancel();
        mask.setAlpha(0f);
        mask.animate().alpha(1f).setDuration(200).start();
        panel.post(() -> {
            float w = panel.getWidth();
            if (w <= 0) w = UiKit.dp(panel.getContext(), 320);
            panel.setTranslationX(w);
            panel.animate().translationX(0f).setDuration(280).setInterpolator(DECEL).start();
        });
    }

    public static void slideOutEnd(View mask, View panel, Runnable end) {
        mask.animate().cancel();
        panel.animate().cancel();
        mask.animate().alpha(0f).setDuration(160).start();
        float w = panel.getWidth();
        if (w <= 0) w = UiKit.dp(panel.getContext(), 320);
        panel.animate().translationX(w).setDuration(220).setInterpolator(ACCEL).withEndAction(() -> {
            if (end != null) end.run();
        }).start();
    }

    public static void popIn(View panel) {
        panel.animate().cancel();
        panel.setAlpha(0f);
        panel.setScaleX(0.94f);
        panel.setScaleY(0.94f);
        panel.post(() -> {
            panel.setPivotX(panel.getWidth());
            panel.setPivotY(0f);
            panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).setInterpolator(DECEL).start();
        });
    }

    public static void popOut(View panel, Runnable end) {
        panel.animate().cancel();
        panel.animate().alpha(0f).scaleX(0.96f).scaleY(0.96f).setDuration(140).setInterpolator(ACCEL)
                .withEndAction(() -> {
                    panel.setAlpha(1f);
                    panel.setScaleX(1f);
                    panel.setScaleY(1f);
                    if (end != null) end.run();
                }).start();
    }

    public static void toastIn(View bar) {
        bar.animate().cancel();
        bar.setAlpha(0f);
        bar.setTranslationY(-UiKit.dp(bar.getContext(), 10));
        bar.setVisibility(View.VISIBLE);
        bar.animate().alpha(1f).translationY(0f).setDuration(200).setInterpolator(DECEL).start();
    }

    public static void toastOut(View bar) {
        bar.animate().cancel();
        bar.animate().alpha(0f).translationY(-UiKit.dp(bar.getContext(), 8)).setDuration(180)
                .withEndAction(() -> {
                    bar.setVisibility(View.GONE);
                    bar.setAlpha(1f);
                    bar.setTranslationY(0f);
                }).start();
    }
}
