package com.example.oareimbursejava.sign;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.ui.UiKit;

/** 表单和审批里共用的签名区。可手写，也可添加当前账号已保存的签名。 */
public class SignaturePad extends LinearLayout {

    private final SignatureView board;
    private final TextView status;
    private final TextView reuseBtn;
    private final String username;

    public SignaturePad(Context ctx, String savedPng, String username) {
        super(ctx);
        this.username = username == null ? "" : username;
        setOrientation(VERTICAL);

        board = new SignatureView(ctx);
        board.setContentDescription("手写签名");
        board.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE_2, 1f, 8f));
        LayoutParams boardLp = new LayoutParams(LayoutParams.MATCH_PARENT, UiKit.dp(ctx, 168));
        addView(board, boardLp);

        status = UiKit.text(ctx, "请在上方签名", 12f, Models.INK_3, false);
        LayoutParams statusLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = UiKit.dp(ctx, 8);
        addView(status, statusLp);

        LinearLayout actions = new LinearLayout(ctx);
        actions.setOrientation(HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams actLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        actLp.topMargin = UiKit.dp(ctx, 8);

        reuseBtn = UiKit.btnGhost(ctx, "添加已保存签名", true);
        reuseBtn.setOnClickListener(v -> applySaved());
        actions.addView(reuseBtn, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView save = UiKit.btnGhost(ctx, "保存签名", true);
        save.setOnClickListener(v -> saveCurrent());
        LayoutParams saveLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        saveLp.leftMargin = UiKit.dp(ctx, 8);
        actions.addView(save, saveLp);

        TextView clear = UiKit.btnGhost(ctx, "清空重写", true);
        clear.setOnClickListener(v -> board.clear());
        LayoutParams clearLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        clearLp.leftMargin = UiKit.dp(ctx, 8);
        actions.addView(clear, clearLp);
        addView(actions, actLp);

        board.setListener((points, empty) -> refreshStatus());
        Bitmap saved = SignatureCodec.fromBase64(savedPng);
        if (saved != null) board.setStamp(saved);
        refreshReuseButton();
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

    private void saveCurrent() {
        if (!hasSignature()) {
            Toast.makeText(getContext(), "请先完成签名，再保存", Toast.LENGTH_SHORT).show();
            return;
        }
        String png = exportPngBase64();
        if (!SignatureCodec.hasImage(png)) {
            Toast.makeText(getContext(), "签名保存失败，请重写后再试", Toast.LENGTH_SHORT).show();
            return;
        }
        SavedSignatureStore.save(getContext(), username, png);
        refreshReuseButton();
        Toast.makeText(getContext(), "签名已保存，下次可直接添加", Toast.LENGTH_SHORT).show();
    }

    private void applySaved() {
        String png = SavedSignatureStore.load(getContext(), username);
        Bitmap bitmap = SignatureCodec.fromBase64(png);
        if (bitmap == null) {
            refreshReuseButton();
            Toast.makeText(getContext(), "还没有保存过签名，请先手写并保存", Toast.LENGTH_SHORT).show();
            return;
        }
        board.setStamp(bitmap);
        refreshStatus();
        Toast.makeText(getContext(), "已添加保存的签名，仍可清空后重写", Toast.LENGTH_SHORT).show();
    }

    private void refreshReuseButton() {
        boolean hasSaved = SavedSignatureStore.hasSaved(getContext(), username);
        reuseBtn.setEnabled(hasSaved);
        reuseBtn.setAlpha(hasSaved ? 1f : 0.45f);
    }

    private void refreshStatus() {
        boolean signed = hasSignature();
        status.setText(signed ? "已签名" : "请在上方手写签名，或添加已保存签名");
        status.setTextColor(signed ? Models.GREEN : Models.INK_3);
    }
}
