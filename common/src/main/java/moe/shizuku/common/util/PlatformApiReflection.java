package moe.shizuku.common.util;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Pure-Java reflective resolvers for framework IPC signatures that changed across
 * Android 16, Android 17 / 17 QPR, and Android 18.
 */
final class PlatformApiReflection {

    private PlatformApiReflection() {
    }

    static Method installedPackagesMethod(Class<?> packageManager, boolean longFlags)
            throws NoSuchMethodException {
        return packageManager.getMethod("getInstalledPackages",
                longFlags ? long.class : int.class, int.class);
    }

    static Object installedPackages(Method method, Object packageManager, long flags, int userId)
            throws Throwable {
        if (method.getParameterTypes()[0] == long.class) {
            return invoke(method, packageManager, Long.valueOf(flags), Integer.valueOf(userId));
        }
        if (flags < Integer.MIN_VALUE || flags > 0xffff_ffffL) {
            throw new IllegalArgumentException("Package flags do not fit legacy 32-bit API: "
                    + Long.toHexString(flags));
        }
        return invoke(method, packageManager, Integer.valueOf((int) flags), Integer.valueOf(userId));
    }

    static Method usersMethod(Class<?> userManager) throws NoSuchMethodException {
        try {
            // Android 17 QPR+ / Android 18 and Android 7-10 use single-boolean getUsers(boolean)
            return userManager.getMethod("getUsers", boolean.class);
        } catch (NoSuchMethodException missingSingleBoolean) {
            // Android 11-16 use getUsers(boolean, boolean, boolean)
            return userManager.getMethod("getUsers", boolean.class, boolean.class, boolean.class);
        }
    }

    static Object users(Method method, Object userManager, boolean excludeDying) throws Throwable {
        if (method.getParameterTypes().length == 1) {
            return invoke(method, userManager, Boolean.valueOf(excludeDying));
        }
        return invoke(method, userManager, Boolean.TRUE, Boolean.valueOf(excludeDying), Boolean.TRUE);
    }

    static Object invoke(Method method, Object receiver, Object... args) throws Throwable {
        try {
            return method.invoke(receiver, args);
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            throw cause == null ? exception : cause;
        }
    }
}
