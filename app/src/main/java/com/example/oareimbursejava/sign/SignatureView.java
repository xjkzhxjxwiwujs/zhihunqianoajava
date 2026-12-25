package com.example.oareimbursejava.sign;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import com.example.oareimbursejava.model.Models;

/**
 * 手写签批画板。鼠标在虚拟机里按下拖动会变成触摸事件。
 * 相邻采样点用二阶贝塞尔连接，避免快速滑动时出现折线。
 */
public class SignatureView extends View {

    public interface Listener {
        void onStrokeChanged(int pointCount, boolean empty);
    }

    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private float lastX;
    private float lastY;
    private boolean hasPoint;
    private int pointCount;
    private Bitmap stamp;
    private Listener listener;

    public SignatureView(Context ctx) {
        super(ctx);
        float stroke = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 3.2f, ctx.getResources().getDisplayMetrics());
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setStrokeJoin(Paint.Join.ROUND);
        ink.setStrokeWidth(stroke);
        ink.setColor(Models.INK);
        hintPaint.setColor(Models.INK_3);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setTextSize(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, 15f, ctx.getResources().getDisplayMetrics()));
        setClickable(true);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public boolean isEmpty() {
        return pointCount == 0 && stamp == null;
    }

    public boolean hasFreshStroke() {
        return pointCount >= 12;
    }

    public void setStamp(Bitmap bitmap) {
        if (stamp != null && stamp != bitmap) releaseStamp();
        stamp = bitmap;
        path.reset();
        hasPoint = false;
        pointCount = 0;
        invalidate();
        notifyChanged();
    }

    public Bitmap exportBitmap() {
        if (pointCount == 0 && stamp != null) {
            return stamp.copy(Bitmap.Config.ARGB_8888, false);
        }
        int w = Math.max(getWidth(), 1);
        int h = Math.max(getHeight(), 1);
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.WHITE);
        canvas.drawPath(path, ink);
        return bitmap;
    }

    public int getPointCount() {
        return pointCount;
    }

    public Path getSignaturePath() {
        return path;
    }

    public Paint getInk() {
        return ink;
    }

    public void clear() {
        path.reset();
        hasPoint = false;
        pointCount = 0;
        releaseStamp();
        invalidate();
        notifyChanged();
    }

    private void releaseStamp() {
        if (stamp != null && !stamp.isRecycled()) stamp.recycle();
        stamp = null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (pointCount == 0 && stamp != null) {
            canvas.drawBitmap(stamp, null, new RectF(0, 0, getWidth(), getHeight()), null);
            return;
        }
        if (pointCount == 0) {
            canvas.drawText("按住并滑动，留下手写签名", getWidth() / 2f, getHeight() / 2f, hintPaint);
        }
        canvas.drawPath(path, ink);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
            if (stamp != null) {
                releaseStamp();
                path.reset();
                pointCount = 0;
            }
            lastX = event.getX();
            lastY = event.getY();
            path.moveTo(lastX, lastY);
            hasPoint = true;
            pointCount++;
            invalidate();
            notifyChanged();
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE && hasPoint) {
            for (int i = 0; i < event.getHistorySize(); i++) {
                append(event.getHistoricalX(i), event.getHistoricalY(i));
            }
            append(event.getX(), event.getY());
            invalidate();
            return true;
        }
        if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) && hasPoint) {
            append(event.getX(), event.getY());
            hasPoint = false;
            invalidate();
            notifyChanged();
            return true;
        }
        return super.onTouchEvent(event);
    }

    private void append(float x, float y) {
        float midX = (lastX + x) / 2f;
        float midY = (lastY + y) / 2f;
        path.quadTo(lastX, lastY, midX, midY);
        lastX = x;
        lastY = y;
        pointCount++;
    }

    private void notifyChanged() {
        if (listener != null) listener.onStrokeChanged(pointCount, pointCount == 0);
    }
}
