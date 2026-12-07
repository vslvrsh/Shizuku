package moe.shizuku.common.util;

import android.os.Build;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Ensures hidden API exemptions are applied at most once per process.
 * Android 18+ warns/restricts duplicate VMRuntime.setHiddenApiExemptions() calls.
 */
public final class HiddenApiHelper {

    private static final AtomicBoolean EXEMPTED = new AtomicBoolean(false);
    private static final Object LOCK = new Object();

    private HiddenApiHelper() {
    }

    public static void exemptAll() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return;
        if (EXEMPTED.get()) return;

        synchronized (LOCK) {
            if (EXEMPTED.get()) return;

            boolean ok = false;
            try {
                Class<?> bypassClass = Class.forName("org.lsposed.hiddenapibypass.HiddenApiBypass");
                Method setExemptions = bypassClass.getDeclaredMethod("setHiddenApiExemptions", String[].class);
                Object result = setExemptions.invoke(null, (Object) new String[]{""});
                ok = result instanceof Boolean && (Boolean) result;
            } catch (Throwable ignored) {
            }

            if (!ok) {
                try {
                    Class<?> vmRuntimeClass = Class.forName("dalvik.system.VMRuntime");
                    Method getRuntime = vmRuntimeClass.getDeclaredMethod("getRuntime");
                    Object runtime = getRuntime.invoke(null);
                    if (runtime != null) {
                        Method setExemptions = vmRuntimeClass.getDeclaredMethod("setHiddenApiExemptions", String[].class);
                        setExemptions.invoke(runtime, (Object) new String[]{"L"});
                        ok = true;
                    }
                } catch (Throwable ignored) {
                }
            }

            if (ok) {
                EXEMPTED.set(true);
            }
        }
    }
}
