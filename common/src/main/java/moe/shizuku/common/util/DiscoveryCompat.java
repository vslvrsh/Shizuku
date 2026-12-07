package moe.shizuku.common.util;

import android.content.pm.IPackageManager;
import android.content.pm.PackageInfo;
import android.content.pm.ParceledListSlice;
import android.content.pm.UserInfo;
import android.os.Build;
import android.os.IUserManager;
import android.util.ArraySet;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import rikka.hidden.compat.util.SystemServiceBinder;

/**
 * Compatibility helpers for platform package and user enumeration across Android 7 through Android 18+.
 */
public final class DiscoveryCompat {

    public static final String TAG = "ShizukuDiscovery";

    private static final SystemServiceBinder<IPackageManager> PACKAGE_MANAGER =
            new SystemServiceBinder<>("package", IPackageManager.Stub::asInterface);
    private static final SystemServiceBinder<IUserManager> USER_MANAGER =
            new SystemServiceBinder<>("user", IUserManager.Stub::asInterface);

    private DiscoveryCompat() {
    }

    @SuppressWarnings("unchecked")
    public static List<PackageInfo> getInstalledPackages(long flags, int userId) throws Throwable {
        IPackageManager packageManager = PACKAGE_MANAGER.get();
        if (packageManager == null) {
            throw new IllegalStateException("Package manager service is unavailable");
        }
        Method method = PlatformApiReflection.installedPackagesMethod(
                IPackageManager.class, Build.VERSION.SDK_INT >= 33);
        Object value = PlatformApiReflection.installedPackages(method, packageManager, flags, userId);
        if (value == null) {
            return Collections.emptyList();
        }
        if (value instanceof ParceledListSlice<?>) {
            List<PackageInfo> packages = ((ParceledListSlice<PackageInfo>) value).getList();
            return packages != null ? packages : Collections.emptyList();
        }
        // Fallback if a future Android 18+ build returns a container with getList() not extending ParceledListSlice
        Method getListMethod = value.getClass().getMethod("getList");
        Object listObj = PlatformApiReflection.invoke(getListMethod, value);
        if (listObj instanceof List<?>) {
            return (List<PackageInfo>) listObj;
        }
        throw new IllegalStateException("Unsupported getInstalledPackages return type: " + value.getClass().getName());
    }

    public static List<PackageInfo> getInstalledPackagesNoThrow(long flags, int userId) {
        try {
            return getInstalledPackages(flags, userId);
        } catch (Throwable failure) {
            Log.w(TAG, "getInstalledPackages failed userId=" + userId + " flags=0x"
                    + Long.toHexString(flags), failure);
            return Collections.emptyList();
        }
    }

    @SuppressWarnings("unchecked")
    public static List<UserInfo> getUsers(boolean excludeDying) throws Throwable {
        IUserManager userManager = USER_MANAGER.get();
        if (userManager == null) {
            throw new IllegalStateException("User manager service is unavailable");
        }
        Method method = PlatformApiReflection.usersMethod(IUserManager.class);
        Object value = PlatformApiReflection.users(method, userManager, excludeDying);
        if (!(value instanceof List<?>)) {
            throw new IllegalStateException("getUsers returned "
                    + (value == null ? "null" : value.getClass().getName()));
        }
        return (List<UserInfo>) value;
    }

    public static Collection<Integer> getUserIdsNoThrow() {
        Set<Integer> result = new ArraySet<>();
        try {
            for (UserInfo user : getUsers(true)) {
                if (user != null) {
                    result.add(user.id);
                }
            }
        } catch (Throwable failure) {
            Log.w(TAG, "getUsers failed; falling back to userId=0", failure);
        }
        if (result.isEmpty()) {
            result.add(0);
        }
        return result;
    }
}
