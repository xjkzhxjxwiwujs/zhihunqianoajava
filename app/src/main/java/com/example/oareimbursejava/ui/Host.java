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
    void requestPickFile(String mimeType, FilePickCallback callback);
    View findTourTarget(String key);

    interface FilePickCallback {
        void onPicked(Uri uri, String displayName);
    }
}
