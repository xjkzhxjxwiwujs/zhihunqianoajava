package com.example.oareimbursejava.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * 原生 Canvas 绘制图标工厂，1:1 对照 icons.js 与 index.html 内联 SVG 图标。
 */
public final class IconFactory {

    public static ImageView iconView(Context ctx, String name, int sizeDp, int color) {
        ImageView iv = new ImageView(ctx);
        int px = UiKit.dp(ctx, sizeDp);
        iv.setImageDrawable(create(name, color));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new android.widget.LinearLayout.LayoutParams(px, px));
        return iv;
    }

    public static Drawable create(final String name, final int color) {
        return new Drawable() {
            private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

            {
                stroke.setStyle(Paint.Style.STROKE);
                stroke.setColor(color);
                stroke.setStrokeCap(Paint.Cap.ROUND);
                stroke.setStrokeJoin(Paint.Join.ROUND);
                fill.setStyle(Paint.Style.FILL);
                fill.setColor(color);
            }

            @Override
            public void draw(@NonNull Canvas c) {
                Rect b = getBounds();
                float w = b.width();
                float h = b.height();
                if (w <= 0 || h <= 0) return;
                float s = Math.min(w, h) / 24f;
                c.save();
                c.translate(b.left + (w - 24f * s) / 2f, b.top + (h - 24f * s) / 2f);
                c.scale(s, s);
                stroke.setStrokeWidth(1.85f);

                switch (name == null ? "" : name) {
                    case "brand": {
                        Path cap = new Path();
                        cap.moveTo(4, 7); cap.lineTo(12, 3); cap.lineTo(20, 7); cap.lineTo(12, 11); cap.close();
                        fill.setAlpha(242);
                        c.drawPath(cap, fill);
                        fill.setAlpha(255);
                        Path body = new Path();
                        body.moveTo(6, 10); body.lineTo(6, 15);
                        body.cubicTo(6, 16.5f, 8.7f, 18, 12, 18);
                        body.cubicTo(15.3f, 18, 18, 16.5f, 18, 15);
                        body.lineTo(18, 10);
                        c.drawPath(body, stroke);
                        break;
                    }
                    case "dashboard": {
                        c.drawRoundRect(new RectF(3, 3, 10, 12), 1.5f, 1.5f, stroke);
                        c.drawRoundRect(new RectF(14, 3, 21, 8), 1.5f, 1.5f, stroke);
                        c.drawRoundRect(new RectF(14, 12, 21, 21), 1.5f, 1.5f, stroke);
                        c.drawRoundRect(new RectF(3, 16, 10, 21), 1.5f, 1.5f, stroke);
                        break;
                    }
                    case "plus": {
                        c.drawLine(12, 5, 12, 19, stroke);
                        c.drawLine(5, 12, 19, 12, stroke);
                        break;
                    }
                    case "doc": {
                        Path p = new Path();
                        p.moveTo(6, 3); p.lineTo(15, 3); p.lineTo(19, 7); p.lineTo(19, 21); p.lineTo(6, 21); p.close();
                        c.drawPath(p, stroke);
                        c.drawLine(14, 3, 14, 8, stroke);
                        c.drawLine(14, 8, 19, 8, stroke);
                        c.drawLine(9, 13, 16, 13, stroke);
                        c.drawLine(9, 17, 14, 17, stroke);
                        break;
                    }
                    case "todo":
                    case "approved": {
                        c.drawCircle(12, 12, 9.5f, stroke);
                        Path ck = new Path();
                        ck.moveTo(8, 12); ck.lineTo(11, 15); ck.lineTo(16.5f, 9);
                        c.drawPath(ck, stroke);
                        break;
                    }
                    case "approval_nav": {
                        Path ck = new Path();
                        ck.moveTo(9, 11); ck.lineTo(12, 14); ck.lineTo(19, 7);
                        c.drawPath(ck, stroke);
                        Path box = new Path();
                        box.moveTo(20, 12); box.lineTo(20, 18);
                        box.arcTo(new RectF(16, 16, 20, 20), 0, 90);
                        box.lineTo(6, 20);
                        box.arcTo(new RectF(4, 16, 8, 20), 90, 90);
                        box.lineTo(4, 6);
                        box.arcTo(new RectF(4, 4, 8, 8), 180, 90);
                        box.lineTo(15, 4);
                        c.drawPath(box, stroke);
                        break;
                    }
                    case "chart": {
                        c.drawLine(4, 19, 4, 5, stroke);
                        c.drawLine(4, 19, 20, 19, stroke);
                        c.drawLine(8, 16, 8, 12, stroke);
                        c.drawLine(12, 16, 12, 8, stroke);
                        c.drawLine(16, 16, 16, 10, stroke);
                        break;
                    }
                    case "ocr": {
                        c.drawLine(4, 7, 20, 7, stroke);
                        c.drawLine(4, 12, 20, 12, stroke);
                        c.drawLine(4, 17, 14, 17, stroke);
                        c.drawCircle(18, 17, 2.5f, stroke);
                        c.drawLine(20, 19, 22, 21, stroke);
                        break;
                    }
                    case "help": {
                        c.drawCircle(12, 12, 9, stroke);
                        Path q = new Path();
                        q.moveTo(9.5f, 9.5f);
                        q.cubicTo(9.5f, 7.5f, 14.5f, 7.5f, 14.5f, 10.5f);
                        q.cubicTo(14.5f, 12.2f, 12, 12.5f, 12, 13.8f);
                        c.drawPath(q, stroke);
                        c.drawCircle(12, 17, 1f, fill);
                        break;
                    }
                    case "search": {
                        c.drawCircle(11, 11, 7, stroke);
                        c.drawLine(20, 20, 16.2f, 16.2f, stroke);
                        break;
                    }
                    case "shield": {
                        Path sh = new Path();
                        sh.moveTo(12, 3); sh.lineTo(20, 6); sh.lineTo(20, 12);
                        sh.cubicTo(20, 17, 16.5f, 19.5f, 12, 21);
                        sh.cubicTo(7.5f, 19.5f, 4, 17, 4, 12);
                        sh.lineTo(4, 6); sh.close();
                        c.drawPath(sh, stroke);
                        Path ck = new Path();
                        ck.moveTo(9, 12); ck.lineTo(11, 14); ck.lineTo(15, 10);
                        c.drawPath(ck, stroke);
                        break;
                    }
                    case "bell":
                    case "remind": {
                        Path b2 = new Path();
                        b2.moveTo(6, 9);
                        b2.arcTo(new RectF(6, 3, 18, 15), 180, 180);
                        b2.cubicTo(18, 14, 20, 15, 20, 15);
                        b2.lineTo(4, 15);
                        b2.cubicTo(4, 15, 6, 14, 6, 9);
                        c.drawPath(b2, stroke);
                        c.drawArc(new RectF(10, 17, 14, 21), 0, 180, false, stroke);
                        break;
                    }
                    case "menu": {
                        c.drawLine(4, 7, 20, 7, stroke);
                        c.drawLine(4, 12, 20, 12, stroke);
                        c.drawLine(4, 17, 20, 17, stroke);
                        break;
                    }
                    case "airplane": {
                        Path ap = new Path();
                        ap.moveTo(12, 2.5f); ap.lineTo(14, 9); ap.lineTo(21, 14); ap.lineTo(21, 16.5f);
                        ap.lineTo(14, 13.5f); ap.lineTo(14, 18); ap.lineTo(16.5f, 21); ap.lineTo(12, 19.5f);
                        ap.lineTo(7.5f, 21); ap.lineTo(10, 18); ap.lineTo(10, 13.5f); ap.lineTo(3, 16.5f);
                        ap.lineTo(3, 14); ap.lineTo(10, 9); ap.close();
                        c.drawPath(ap, stroke);
                        break;
                    }
                    case "receipt": {
                        c.drawRoundRect(new RectF(4, 3, 20, 21), 2, 2, stroke);
                        c.drawLine(7.5f, 8, 16.5f, 8, stroke);
                        c.drawLine(7.5f, 12, 12, 12, stroke);
                        Path ck = new Path();
                        ck.moveTo(10.5f, 16); ck.lineTo(13, 18); ck.lineTo(17, 13.5f);
                        c.drawPath(ck, stroke);
                        break;
                    }
                    case "experiment": {
                        c.drawLine(7, 3, 17, 3, stroke);
                        Path f = new Path();
                        f.moveTo(9.5f, 3); f.lineTo(9.5f, 9.5f); f.lineTo(4.5f, 19);
                        f.cubicTo(4, 20, 4.7f, 21, 5.8f, 21); f.lineTo(18.2f, 21);
                        f.cubicTo(19.3f, 21, 20, 20, 19.5f, 19); f.lineTo(14.5f, 9.5f); f.lineTo(14.5f, 3);
                        c.drawPath(f, stroke);
                        c.drawLine(7, 15.5f, 17, 15.5f, stroke);
                        break;
                    }
                    case "box": {
                        c.drawRoundRect(new RectF(3.5f, 7, 20.5f, 21), 1.5f, 1.5f, stroke);
                        Path lid = new Path();
                        lid.moveTo(3.5f, 7.5f); lid.lineTo(6.5f, 3.5f); lid.lineTo(17.5f, 3.5f); lid.lineTo(20.5f, 7.5f);
                        c.drawPath(lid, stroke);
                        c.drawLine(9, 12, 15, 12, stroke);
                        break;
                    }
                    case "trophy": {
                        Path cup = new Path();
                        cup.moveTo(6, 3); cup.lineTo(18, 3); cup.lineTo(18, 10);
                        cup.cubicTo(18, 13.5f, 15.3f, 16, 12, 16);
                        cup.cubicTo(8.7f, 16, 6, 13.5f, 6, 10); cup.close();
                        c.drawPath(cup, stroke);
                        c.drawLine(12, 16, 12, 19, stroke);
                        c.drawLine(8, 21, 16, 21, stroke);
                        c.drawLine(3, 6, 6, 6, stroke);
                        c.drawLine(18, 6, 21, 6, stroke);
                        break;
                    }
                    case "user": {
                        c.drawCircle(12, 8, 4, stroke);
                        c.drawArc(new RectF(4, 15, 20, 26), 180, 180, false, stroke);
                        break;
                    }
                    case "lock": {
                        c.drawRoundRect(new RectF(5, 10, 19, 20), 2, 2, stroke);
                        c.drawArc(new RectF(8, 4, 16, 14), 180, 180, false, stroke);
                        break;
                    }
                    case "refresh": {
                        c.drawArc(new RectF(4, 4, 20, 20), 30, 130, false, stroke);
                        c.drawArc(new RectF(4, 4, 20, 20), 210, 130, false, stroke);
                        c.drawLine(4, 7, 4, 4, stroke); c.drawLine(4, 4, 8, 4, stroke);
                        c.drawLine(20, 17, 20, 20, stroke); c.drawLine(20, 20, 16, 20, stroke);
                        break;
                    }
                    case "clock":
                    case "history": {
                        c.drawCircle(12, 12, 9, stroke);
                        c.drawLine(12, 7, 12, 12, stroke);
                        c.drawLine(12, 12, 16, 15, stroke);
                        break;
                    }
                    case "caution": {
                        Path tri = new Path();
                        tri.moveTo(12, 3); tri.lineTo(2, 21); tri.lineTo(22, 21); tri.close();
                        c.drawPath(tri, stroke);
                        c.drawLine(12, 9.5f, 12, 14.5f, stroke);
                        c.drawCircle(12, 17.5f, 1f, fill);
                        break;
                    }
                    case "check": {
                        Path ck = new Path();
                        ck.moveTo(4.5f, 12.5f); ck.lineTo(9.5f, 17.5f); ck.lineTo(19.5f, 6.5f);
                        c.drawPath(ck, stroke);
                        break;
                    }
                    case "close": {
                        c.drawLine(6, 6, 18, 18, stroke);
                        c.drawLine(18, 6, 6, 18, stroke);
                        break;
                    }
                    case "back": {
                        Path bp = new Path();
                        bp.moveTo(9, 7); bp.lineTo(4, 11); bp.lineTo(9, 15);
                        c.drawPath(bp, stroke);
                        Path arc = new Path();
                        arc.moveTo(4, 11); arc.lineTo(14, 11);
                        arc.arcTo(new RectF(10, 11, 20, 21), 270, 180);
                        arc.lineTo(7, 21);
                        c.drawPath(arc, stroke);
                        break;
                    }
                    case "del": {
                        c.drawLine(4, 6, 20, 6, stroke);
                        c.drawRect(new RectF(6, 6, 18, 21), stroke);
                        c.drawLine(9, 3, 15, 3, stroke);
                        c.drawLine(10, 10, 10, 17, stroke);
                        c.drawLine(14, 10, 14, 17, stroke);
                        break;
                    }
                    case "download": {
                        c.drawLine(12, 4, 12, 16, stroke);
                        Path arr = new Path();
                        arr.moveTo(8, 12); arr.lineTo(12, 16); arr.lineTo(16, 12);
                        c.drawPath(arr, stroke);
                        c.drawLine(4, 20, 20, 20, stroke);
                        break;
                    }
                    case "edit": {
                        Path box = new Path();
                        box.moveTo(19, 13); box.lineTo(19, 20); box.lineTo(4, 20); box.lineTo(4, 5); box.lineTo(11, 5);
                        c.drawPath(box, stroke);
                        Path pen = new Path();
                        pen.moveTo(9, 15); pen.lineTo(18.5f, 5.5f); pen.lineTo(20.5f, 7.5f); pen.lineTo(11, 17); pen.close();
                        c.drawPath(pen, stroke);
                        break;
                    }
                    case "folder":
                    case "grid": {
                        c.drawRoundRect(new RectF(3, 3, 10, 10), 1.5f, 1.5f, stroke);
                        c.drawRoundRect(new RectF(14, 3, 21, 10), 1.5f, 1.5f, stroke);
                        c.drawRoundRect(new RectF(3, 14, 10, 21), 1.5f, 1.5f, stroke);
                        c.drawRoundRect(new RectF(14, 14, 21, 21), 1.5f, 1.5f, stroke);
                        break;
                    }
                    case "clipboard": {
                        c.drawRoundRect(new RectF(5, 4, 19, 21), 1.5f, 1.5f, stroke);
                        c.drawRoundRect(new RectF(9, 2, 15, 6), 1, 1, stroke);
                        c.drawLine(8, 11, 16, 11, stroke);
                        c.drawLine(8, 15, 14, 15, stroke);
                        break;
                    }
                    case "message":
                    case "mail": {
                        c.drawRoundRect(new RectF(3, 5, 21, 19), 1.5f, 1.5f, stroke);
                        Path m = new Path();
                        m.moveTo(3, 6); m.lineTo(12, 13); m.lineTo(21, 6);
                        c.drawPath(m, stroke);
                        break;
                    }
                    case "bank": {
                        c.drawRoundRect(new RectF(3, 7, 21, 19), 2, 2, stroke);
                        c.drawLine(3, 11, 21, 11, stroke);
                        c.drawLine(7, 15, 12, 15, stroke);
                        break;
                    }
                    case "rmb": {
                        c.drawCircle(12, 12, 9, stroke);
                        Path y = new Path();
                        y.moveTo(8.5f, 7.5f); y.lineTo(12, 11.5f); y.lineTo(15.5f, 7.5f);
                        c.drawPath(y, stroke);
                        c.drawLine(12, 11.5f, 12, 17, stroke);
                        c.drawLine(9, 13, 15, 13, stroke);
                        c.drawLine(9, 15.5f, 15, 15.5f, stroke);
                        break;
                    }
                    case "fire": {
                        Path f = new Path();
                        f.moveTo(12, 3);
                        f.cubicTo(16, 7, 19, 10, 19, 14.5f);
                        f.cubicTo(19, 18.5f, 15.8f, 21, 12, 21);
                        f.cubicTo(8.2f, 21, 5, 18.5f, 5, 14.5f);
                        f.cubicTo(5, 11, 8, 8.5f, 10, 6);
                        f.cubicTo(10, 8.5f, 11.5f, 9.5f, 12, 3);
                        c.drawPath(f, stroke);
                        break;
                    }
                    case "book": {
                        c.drawRoundRect(new RectF(4, 3, 20, 21), 2, 2, stroke);
                        c.drawLine(8, 3, 8, 21, stroke);
                        c.drawLine(11, 8, 17, 8, stroke);
                        c.drawLine(11, 12, 16, 12, stroke);
                        break;
                    }
                    case "play": {
                        Path p = new Path();
                        p.moveTo(8, 5); p.lineTo(19, 12); p.lineTo(8, 19); p.close();
                        c.drawPath(p, stroke);
                        break;
                    }
                    case "logout": {
                        Path l = new Path();
                        l.moveTo(15, 4); l.lineTo(18, 4); l.arcTo(new RectF(16, 4, 20, 8), 270, 90);
                        l.lineTo(20, 18); l.arcTo(new RectF(16, 16, 20, 20), 0, 90); l.lineTo(15, 20);
                        c.drawPath(l, stroke);
                        Path arr = new Path();
                        arr.moveTo(10, 17); arr.lineTo(5, 12); arr.lineTo(10, 7);
                        c.drawPath(arr, stroke);
                        c.drawLine(5, 12, 16, 12, stroke);
                        break;
                    }
                    case "down": {
                        Path d = new Path();
                        d.moveTo(6, 9); d.lineTo(12, 15); d.lineTo(18, 9);
                        c.drawPath(d, stroke);
                        break;
                    }
                    case "info":
                    default: {
                        c.drawCircle(12, 12, 9, stroke);
                        c.drawCircle(12, 8, 1f, fill);
                        c.drawLine(12, 11.5f, 12, 16.5f, stroke);
                        break;
                    }
                }
                c.restore();
            }

            @Override
            public void setAlpha(int alpha) {
                stroke.setAlpha(alpha);
                fill.setAlpha(alpha);
            }

            @Override
            public void setColorFilter(@Nullable ColorFilter colorFilter) {
                stroke.setColorFilter(colorFilter);
                fill.setColorFilter(colorFilter);
            }

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        };
    }
}
