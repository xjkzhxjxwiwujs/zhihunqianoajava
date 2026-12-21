package com.example.oareimbursejava.sign;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.ui.UiKit;

/** 表单和审批里共用的手写签名区，样式跟现有卡片一致。 */
public class SignaturePad extends LinearLayout {

    private final SignatureView board;
    private final TextView status;

    public SignaturePad(Context ctx, String savedPng) {
        super(ctx);
        setOrientation(VERTICAL);

        board = new SignatureView(ctx);
        board.setContentDescription("手写签名");
        board.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE_2, 1f, 8f));
        LayoutParams boardLp = new LayoutParams(LayoutParams.MATCH_PARENT, UiKit.dp(ctx, 168));
        addView(board, boardLp);

        LinearLayout actions = new LinearLayout(ctx);
        actions.setOrientation(HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        status = UiKit.text(ctx, "请在上方签名", 12f, Models.INK_3, false);
        actions.addView(status, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        TextView clear = UiKit.btnGhost(ctx, "清空重写", true);
        clear.setOnClickListener(v -> board.clear());
        actions.addView(clear);
        LayoutParams actLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        actLp.topMargin = UiKit.dp(ctx, 8);
        addView(actions, actLp);

        board.setListener((points, empty) -> refreshStatus());
        Bitmap saved = SignatureCodec.fromBase64(savedPng);
        if (saved != null) board.setStamp(saved);
        refreshStatus();
    }

    public boolean hasSignature() {
        return board.hasFreshStroke() || !board.isEmpty();
    }

    public String exportPngBase64() {
        if (!hasSignature()) return "";
        Bitmap bitmap = board.exportBitmap();
        String text = SignatureCodec.toBase64(bitmap);
        if (bitmap != null) bitmap.recycle();
        return text;
    }

    private void refreshStatus() {
        boolean signed = hasSignature();
        status.setText(signed ? "已签名" : "请在上方签名");
        status.setTextColor(signed ? Models.GREEN : Models.INK_3);
    }
}
