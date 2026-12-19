package com.example.oareimbursejava.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.util.Locale;
import java.util.Random;

/** 登录页图形验证码。 */
public class CaptchaView extends View {

    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int[] COLORS = {0xFF1E5C4F, 0xFFB4463C, 0xFF8B6914, 0xFF3D5A80};

    private final Random random = new Random();
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private String code = "";
    private final float[][] lines = new float[4][4];
    private final float[] angles = new float[4];

    public CaptchaView(Context context) {
        super(context);
        bgPaint.setColor(0xFFF5F3EC);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(0xFFE5E7EB);
        borderPaint.setStrokeWidth(UiKit.dp(context, 1));
        linePaint.setColor(0x401E5C4F);
        linePaint.setStrokeWidth(UiKit.dp(context, 1.2f));
        textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);
        setClickable(true);
        regenerate();
    }

    public void regenerate() {
        StringBuilder sb = new StringBuilder(4);
        for (int i = 0; i < 4; i++) {
            sb.append(CHARS.charAt(random.nextInt(CHARS.length())));
            angles[i] = (random.nextFloat() - 0.5f) * 24f;
        }
        code = sb.toString();
        for (int i = 0; i < 4; i++) {
            lines[i][0] = random.nextFloat();
            lines[i][1] = random.nextFloat();
            lines[i][2] = random.nextFloat();
            lines[i][3] = random.nextFloat();
        }
        invalidate();
    }

    public String getCode() {
        return code;
    }

    public boolean verify(String input) {
        if (input == null || code == null || code.length() != 4) return false;
        String typed = input.trim();
        if (typed.length() != code.length()) return false;
        return code.toUpperCase(Locale.ROOT).equals(typed.toUpperCase(Locale.ROOT));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float r = UiKit.dp(getContext(), 8);
        RectF rect = new RectF(1, 1, w - 1, h - 1);
        canvas.drawRoundRect(rect, r, r, bgPaint);
        canvas.drawRoundRect(rect, r, r, borderPaint);

        for (int i = 0; i < 4; i++) {
            canvas.drawLine(lines[i][0] * w, lines[i][1] * h, lines[i][2] * w, lines[i][3] * h, linePaint);
        }

        textPaint.setTextSize(h * 0.58f);
        float step = w / 4.4f;
        float startX = w * 0.16f;
        float baseY = h * 0.68f;
        for (int i = 0; i < code.length(); i++) {
            textPaint.setColor(COLORS[i % COLORS.length]);
            canvas.save();
            canvas.translate(startX + i * step, baseY);
            canvas.rotate(angles[i]);
            canvas.drawText(String.valueOf(code.charAt(i)), 0, 0, textPaint);
            canvas.restore();
        }
    }
}
