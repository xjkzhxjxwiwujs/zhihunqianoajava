package com.example.oareimbursejava.ui;

import android.net.Uri;
import android.view.View;

import com.example.oareimbursejava.data.AppStore;

public interface Host {
    AppStore store();
    void toast(String msg, boolean isError);
    void go(String page);
    void goMine(String tab);
    void startCreate(String type, Long editId);
    void openClaimDrawer(long claimId);
    void openTodoDrawer(long todoId);
    void openNoticeDrawer();
    void startTour();
    void onLoginSuccess();
    void switchUser(String username);
    void logout();
    void refreshChrome();

    /** 软键盘弹出后把页面底部（上一步 / 下一步）滚进可视区。 */
    void ensureFooterVisible();
    void requestPickFile(String mimeType, FilePickCallback callback);
    View findTourTarget(String key);

    /** 打开发票二维码扫描（拍照 / 相册），结果异步回调。 */
    void scanInvoiceQr(QrScanCallback callback);

    interface FilePickCallback {
        void onPicked(Uri uri, String displayName);
    }

    interface QrScanCallback {
        void onResult(String raw, String error);
    }
}
