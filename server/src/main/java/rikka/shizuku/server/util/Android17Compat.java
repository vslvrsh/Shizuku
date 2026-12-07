package rikka.shizuku.server.util;

import android.content.pm.ApplicationInfo;
import android.content.pm.IPackageManager;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.IInterface;
import android.os.RemoteException;
import android.util.Log;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;

import rikka.hidden.compat.PackageManagerApis;
import rikka.hidden.compat.PermissionManagerApis;
import rikka.hidden.compat.util.SystemServiceBinder;

public class Android17Compat {

    private static final String TAG = "ShizukuAndroid17Compat";
    private static final int DEVICE_ID_DEFAULT = 0;
    private static final String PERSISTENT_DEVICE_ID_DEFAULT = "default:0";

    private static final SystemServiceBinder<IPackageManager> PACKAGE_MANAGER =
            new SystemServiceBinder<>("package", IPackageManager.Stub::asInterface);

    private static final SystemServiceBinder<IInterface> PERMISSION_MANAGER =
            new SystemServiceBinder<>("permissionmgr", Android17Compat::asPermissionManagerInterface);

    private static volatile Method sGetPackageInfoMethod;
    private static volatile Method sGetApplicationInfoMethod;
    private static volatile Method sGrantRuntimePermissionMethod;
    private static volatile Method sRevokeRuntimePermissionMethod;
    private static volatile Method sCheckPermissionMethod;
    private static volatile Method sCheckPermissionUidMethod;

    private static IInterface asPermissionManagerInterface(IBinder binder) {
        if (binder == null) return null;
        try {
            Class<?> stubClass = Class.forName("android.permission.IPermissionManager$Stub");
            return (IInterface) stubClass.getDeclaredMethod("asInterface", IBinder.class).invoke(null, binder);
        } catch (Throwable e) {
            Log.e(TAG, "Failed to resolve IPermissionManager$Stub", e);
            return null;
        }
    }

    private static Object getPackageManager() {
        return PACKAGE_MANAGER.get();
    }

    private static Object getPermissionManager() {
        return PERMISSION_MANAGER.get();
    }

    public static PackageInfo getPackageInfo(String packageName, long flags, int userId) {
        try {
            PackageInfo info = PackageManagerApis.getPackageInfo(packageName, flags, userId);
            if (info != null) return info;
        } catch (Throwable ignored) {
        }

        try {
            Object pm = getPackageManager();
            if (pm == null) return null;
            if (sGetPackageInfoMethod == null) {
                synchronized (Android17Compat.class) {
                    if (sGetPackageInfoMethod == null) {
                        sGetPackageInfoMethod = findMethod(pm, "getPackageInfo", String.class, long.class);
                        if (sGetPackageInfoMethod == null) {
                            sGetPackageInfoMethod = findMethod(pm, "getPackageInfo", String.class, int.class);
                        }
                    }
                }
            }
            if (sGetPackageInfoMethod != null) {
                Object flagArg = sGetPackageInfoMethod.getParameterTypes()[1] == long.class ? flags : (int) flags;
                return (PackageInfo) invokeWithUserAndDevice(pm, sGetPackageInfoMethod, new Object[]{packageName, flagArg}, userId);
            }
        } catch (Throwable ex) {
            Log.e(TAG, "Fallback for getPackageInfo failed", ex);
        }
        return null;
    }

    public static ApplicationInfo getApplicationInfo(String packageName, long flags, int userId) {
        try {
            ApplicationInfo info = PackageManagerApis.getApplicationInfo(packageName, flags, userId);
            if (info != null) return info;
        } catch (Throwable ignored) {
        }

        try {
            Object pm = getPackageManager();
            if (pm == null) return null;
            if (sGetApplicationInfoMethod == null) {
                synchronized (Android17Compat.class) {
                    if (sGetApplicationInfoMethod == null) {
                        sGetApplicationInfoMethod = findMethod(pm, "getApplicationInfo", String.class, long.class);
                        if (sGetApplicationInfoMethod == null) {
                            sGetApplicationInfoMethod = findMethod(pm, "getApplicationInfo", String.class, int.class);
                        }
                    }
                }
            }
            if (sGetApplicationInfoMethod != null) {
                Object flagArg = sGetApplicationInfoMethod.getParameterTypes()[1] == long.class ? flags : (int) flags;
                ApplicationInfo info = (ApplicationInfo) invokeWithUserAndDevice(pm, sGetApplicationInfoMethod, new Object[]{packageName, flagArg}, userId);
                if (info != null) return info;
            }
        } catch (Throwable ex) {
            Log.e(TAG, "Fallback for getApplicationInfo failed", ex);
        }

        PackageInfo pi = getPackageInfo(packageName, flags, userId);
        return pi != null ? pi.applicationInfo : null;
    }

    public static List<String> getPackagesForUidNoThrow(int uid) {
        return PackageManagerApis.getPackagesForUidNoThrow(uid);
    }

    public static int checkPermission(String permissionName, String packageName, int userId) {
        try {
            return PermissionManagerApis.checkPermission(permissionName, packageName, userId);
        } catch (RemoteException e) {
            return PackageManager.PERMISSION_DENIED;
        } catch (Throwable ignored) {
        }

        try {
            Object pm = getPermissionManager();
            if (pm != null) {
                if (sCheckPermissionMethod == null) {
                    synchronized (Android17Compat.class) {
                        if (sCheckPermissionMethod == null) {
                            sCheckPermissionMethod = findMethod(pm, "checkPermission", String.class, String.class);
                        }
                    }
                }
                if (sCheckPermissionMethod != null) {
                    Object res = invokeWithUserAndDevice(pm, sCheckPermissionMethod, new Object[]{permissionName, packageName}, userId);
                    if (res instanceof Integer) return (Integer) res;
                }
            }
        } catch (Throwable ex) {
            Log.e(TAG, "Fallback for checkPermission(String, String, int) failed", ex);
        }

        try {
            Object pkgMgr = getPackageManager();
            if (pkgMgr != null) {
                Method pmCheck = findMethod(pkgMgr, "checkPermission", String.class, String.class);
                if (pmCheck != null) {
                    Object res = invokeWithUserAndDevice(pkgMgr, pmCheck, new Object[]{permissionName, packageName}, userId);
                    if (res instanceof Integer) return (Integer) res;
                }
            }
        } catch (Throwable ignored) {
        }
        return PackageManager.PERMISSION_DENIED;
    }

    public static int checkPermission(String permissionName, int uid) {
        try {
            return PermissionManagerApis.checkPermission(permissionName, uid);
        } catch (RemoteException e) {
            return PackageManager.PERMISSION_DENIED;
        } catch (Throwable ignored) {
        }

        try {
            Object pm = getPermissionManager();
            if (pm != null) {
                if (sCheckPermissionUidMethod == null) {
                    synchronized (Android17Compat.class) {
                        if (sCheckPermissionUidMethod == null) {
                            sCheckPermissionUidMethod = findMethod(pm, "checkUidPermission", int.class, String.class);
                            if (sCheckPermissionUidMethod == null) {
                                sCheckPermissionUidMethod = findMethod(pm, "checkUidPermission", String.class, int.class);
                            }
                            if (sCheckPermissionUidMethod == null) {
                                sCheckPermissionUidMethod = findMethod(pm, "checkPermission", String.class, int.class);
                            }
                        }
                    }
                }
                if (sCheckPermissionUidMethod != null) {
                    Class<?>[] paramTypes = sCheckPermissionUidMethod.getParameterTypes();
                    Object res;
                    if (paramTypes.length == 3 && paramTypes[0] == int.class && paramTypes[1] == String.class && paramTypes[2] == int.class) {
                        res = unwrapInvoke(pm, sCheckPermissionUidMethod, uid, permissionName, DEVICE_ID_DEFAULT);
                    } else if (paramTypes.length == 3 && paramTypes[0] == int.class && paramTypes[1] == String.class && paramTypes[2] == String.class) {
                        res = unwrapInvoke(pm, sCheckPermissionUidMethod, uid, permissionName, PERSISTENT_DEVICE_ID_DEFAULT);
                    } else if (paramTypes.length == 3 && paramTypes[0] == String.class && paramTypes[1] == int.class && paramTypes[2] == int.class) {
                        res = unwrapInvoke(pm, sCheckPermissionUidMethod, permissionName, DEVICE_ID_DEFAULT, uid);
                    } else if (paramTypes.length == 3 && paramTypes[0] == String.class && paramTypes[1] == String.class && paramTypes[2] == int.class) {
                        res = unwrapInvoke(pm, sCheckPermissionUidMethod, permissionName, PERSISTENT_DEVICE_ID_DEFAULT, uid);
                    } else if (paramTypes.length == 2 && paramTypes[0] == int.class) {
                        res = unwrapInvoke(pm, sCheckPermissionUidMethod, uid, permissionName);
                    } else {
                        res = unwrapInvoke(pm, sCheckPermissionUidMethod, permissionName, uid);
                    }
                    if (res instanceof Integer) return (Integer) res;
                }
            }
        } catch (Throwable ex) {
            Log.e(TAG, "Fallback for checkPermission(uid) failed", ex);
        }

        try {
            Object pkgMgr = getPackageManager();
            if (pkgMgr != null) {
                Method checkUid = findMethod(pkgMgr, "checkUidPermission", String.class, int.class);
                if (checkUid != null) {
                    Object res = unwrapInvoke(pkgMgr, checkUid, permissionName, uid);
                    if (res instanceof Integer) return (Integer) res;
                }
            }
        } catch (Throwable ignored) {
        }
        return PackageManager.PERMISSION_DENIED;
    }

    public static void grantRuntimePermission(String packageName, String permissionName, int userId) throws RemoteException {
        try {
            PermissionManagerApis.grantRuntimePermission(packageName, permissionName, userId);
            return;
        } catch (RemoteException e) {
            throw e;
        } catch (Throwable ignored) {
        }

        try {
            Object pm = getPermissionManager();
            if (pm == null) return;
            if (sGrantRuntimePermissionMethod == null) {
                synchronized (Android17Compat.class) {
                    if (sGrantRuntimePermissionMethod == null) {
                        sGrantRuntimePermissionMethod = findMethod(pm, "grantRuntimePermission", String.class, String.class);
                    }
                }
            }
            if (sGrantRuntimePermissionMethod != null) {
                invokeWithUserAndDevice(pm, sGrantRuntimePermissionMethod, new Object[]{packageName, permissionName}, userId);
            }
        } catch (RemoteException e) {
            throw e;
        } catch (Throwable ex) {
            Log.e(TAG, "Fallback for grantRuntimePermission failed", ex);
        }
    }

    public static void revokeRuntimePermission(String packageName, String permissionName, int userId) throws RemoteException {
        try {
            PermissionManagerApis.revokeRuntimePermission(packageName, permissionName, userId);
            return;
        } catch (RemoteException e) {
            throw e;
        } catch (Throwable ignored) {
        }

        try {
            Object pm = getPermissionManager();
            if (pm == null) return;
            if (sRevokeRuntimePermissionMethod == null) {
                synchronized (Android17Compat.class) {
                    if (sRevokeRuntimePermissionMethod == null) {
                        sRevokeRuntimePermissionMethod = findMethod(pm, "revokeRuntimePermission", String.class, String.class);
                    }
                }
            }
            if (sRevokeRuntimePermissionMethod != null) {
                Class<?>[] paramTypes = sRevokeRuntimePermissionMethod.getParameterTypes();
                if (paramTypes.length == 5 && paramTypes[2] == String.class && paramTypes[3] == int.class && paramTypes[4] == String.class) {
                    unwrapInvoke(pm, sRevokeRuntimePermissionMethod, packageName, permissionName, PERSISTENT_DEVICE_ID_DEFAULT, userId, "shizuku");
                } else if (paramTypes.length == 5 && paramTypes[2] == int.class && paramTypes[3] == int.class && paramTypes[4] == String.class) {
                    unwrapInvoke(pm, sRevokeRuntimePermissionMethod, packageName, permissionName, DEVICE_ID_DEFAULT, userId, "shizuku");
                } else {
                    invokeWithUserAndDevice(pm, sRevokeRuntimePermissionMethod, new Object[]{packageName, permissionName}, userId);
                }
            }
        } catch (RemoteException e) {
            throw e;
        } catch (Throwable ex) {
            Log.e(TAG, "Fallback for revokeRuntimePermission failed", ex);
        }
    }

    private static Method findMethod(Object obj, String name, Class<?>... prefixTypes) {
        Method bestMethod = null;
        for (Method method : obj.getClass().getMethods()) {
            if (name.equals(method.getName())) {
                Class<?>[] paramTypes = method.getParameterTypes();
                if (paramTypes.length >= prefixTypes.length) {
                    boolean match = true;
                    for (int i = 0; i < prefixTypes.length; i++) {
                        if (paramTypes[i] != prefixTypes[i]) {
                            match = false;
                            break;
                        }
                    }
                    if (match) {
                        if (bestMethod == null || paramTypes.length < bestMethod.getParameterTypes().length) {
                            bestMethod = method;
                        }
                    }
                }
            }
        }
        return bestMethod;
    }

    private static Object invokeWithUserAndDevice(Object obj, Method method, Object[] prefixArgs, int userId) throws Throwable {
        Class<?>[] paramTypes = method.getParameterTypes();
        Object[] args = new Object[paramTypes.length];
        System.arraycopy(prefixArgs, 0, args, 0, Math.min(prefixArgs.length, paramTypes.length));

        int remaining = paramTypes.length - prefixArgs.length;
        if (remaining == 1) {
            args[prefixArgs.length] = userId;
        } else if (remaining >= 2) {
            if (paramTypes[prefixArgs.length] == String.class && paramTypes[prefixArgs.length + 1] == int.class) {
                // (..., String persistentDeviceId, int userId, ...)
                args[prefixArgs.length] = PERSISTENT_DEVICE_ID_DEFAULT;
                args[prefixArgs.length + 1] = userId;
            } else if (paramTypes[prefixArgs.length] == int.class && paramTypes[prefixArgs.length + 1] == int.class) {
                // (..., int deviceId, int userId, ...)
                args[prefixArgs.length] = DEVICE_ID_DEFAULT;
                args[prefixArgs.length + 1] = userId;
            } else {
                args[prefixArgs.length] = userId;
                fillDefaults(paramTypes, args, prefixArgs.length + 1);
            }
            fillDefaults(paramTypes, args, prefixArgs.length + 2);
        }
        return unwrapInvoke(obj, method, args);
    }

    private static void fillDefaults(Class<?>[] paramTypes, Object[] args, int fromIndex) {
        for (int i = fromIndex; i < paramTypes.length; i++) {
            Class<?> pt = paramTypes[i];
            if (pt == int.class) args[i] = 0;
            else if (pt == long.class) args[i] = 0L;
            else if (pt == boolean.class) args[i] = false;
            else args[i] = null;
        }
    }

    private static Object unwrapInvoke(Object obj, Method method, Object... args) throws Throwable {
        try {
            return method.invoke(obj, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            throw cause != null ? cause : e;
        }
    }
}
