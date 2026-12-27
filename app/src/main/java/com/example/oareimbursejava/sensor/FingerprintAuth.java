package com.example.oareimbursejava.sensor;

import android.app.Activity;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;

import java.util.concurrent.Executor;

/** 登录失败后的指纹核验。系统框可取消，演示跳过由登录页自己处理。 */
public final class FingerprintAuth {

    public interface Callback {
        void onSuccess();
        void onFailed(String message);
        void onUnavailable(String message);
        void onCancelled();
    }

    private FingerprintAuth() {}

    public static boolean isReady(Activity activity) {
        return unavailableReason(activity) == null;
    }

    public static String unavailableReason(Activity activity) {
        if (activity == null) return "当前页面无法发起指纹核验";
        if (Build.VERSION.SDK_INT < 28) return "当前系统版本不支持指纹核验，演示时可直接跳过";
        BiometricManager manager = activity.getSystemService(BiometricManager.class);
        if (manager == null) return "没有可用的指纹服务，演示时可直接跳过";
        int code;
        if (Build.VERSION.SDK_INT >= 30) {
            code = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK);
        } else {
            code = manager.canAuthenticate();
        }
        if (code == BiometricManager.BIOMETRIC_SUCCESS) return null;
        if (code == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
            return "这台设备还没有录入指纹，演示时可直接跳过";
        }
        if (code == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE) {
            return "这台设备没有指纹硬件，演示时可直接跳过";
        }
        if (code == BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE) {
            return "指纹硬件暂时不可用，演示时可直接跳过";
        }
        return "指纹核验暂不可用，演示时可直接跳过";
    }

    public static CancellationSignal authenticate(Activity activity, Callback callback) {
        String reason = unavailableReason(activity);
        if (reason != null) {
            callback.onUnavailable(reason);
            return null;
        }
        CancellationSignal signal = new CancellationSignal();
        Executor executor = activity.getMainExecutor();
        BiometricPrompt.Builder builder = new BiometricPrompt.Builder(activity)
                .setTitle("智汇签身份核验")
                .setSubtitle("账号或密码已连续输错 3 次，请验证指纹")
                .setDescription("请使用本机已录入的指纹。演示时可取消后点「演示跳过」。")
                .setNegativeButton("取消", executor, (dialog, which) -> callback.onCancelled());
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK);
        }
        builder.build().authenticate(signal, executor, new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                callback.onSuccess();
            }

            @Override
            public void onAuthenticationFailed() {
                callback.onFailed("指纹没有对上，请再试一次，或点演示跳过");
            }

            @Override
            public void onAuthenticationError(int errorCode, CharSequence errString) {
                if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED
                        || errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED) {
                    callback.onCancelled();
                    return;
                }
                callback.onFailed(errString == null ? "指纹核验失败" : errString.toString());
            }
        });
        return signal;
    }
}
