package moe.shizuku.common.util;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Standalone JVM regression test for Android 17 QPR / Android 18 framework IPC signature resolvers.
 */
public final class PlatformApiReflectionTest {

    public static class Slice {
    }

    public static final class PackageInfoList extends Slice {
    }

    public interface OldPackageManager {
        Slice getInstalledPackages(long flags, int userId) throws Exception;
    }

    public interface NewPackageManager {
        PackageInfoList getInstalledPackages(long flags, int userId);
    }

    public interface LegacyPackageManager {
        Slice getInstalledPackages(int flags, int userId);
    }

    public interface SingleBooleanUsers {
        List<Integer> getUsers(boolean excludeDying);
    }

    public interface ThreeBooleanUsers {
        List<Integer> getUsers(boolean excludePartial, boolean excludeDying, boolean excludePreCreated);
    }

    public static void main(String[] args) throws Throwable {
        packageReturnTypesAndFlags();
        userSignatures();
        failuresRemainFailures();
        System.out.println("PlatformApiReflectionTest PASSED: Android 17 QPR / Android 18 signatures verified.");
    }

    private static void packageReturnTypesAndFlags() throws Throwable {
        Slice oldSlice = new Slice();
        long highFlags = 1L << 40;
        OldPackageManager old = (flags, user) -> {
            check(flags == highFlags && user == 150, "long flags or user changed");
            return oldSlice;
        };
        Method oldMethod = PlatformApiReflection.installedPackagesMethod(OldPackageManager.class, true);
        check(PlatformApiReflection.installedPackages(oldMethod, old, highFlags, 150) == oldSlice,
                "old slice was not retained");

        PackageInfoList newSlice = new PackageInfoList();
        NewPackageManager current = (flags, user) -> newSlice;
        Method newMethod = PlatformApiReflection.installedPackagesMethod(NewPackageManager.class, true);
        check(newMethod.getReturnType() == PackageInfoList.class, "new return type was not resolved");
        check(PlatformApiReflection.installedPackages(newMethod, current, 0, 0) == newSlice,
                "Android 17/18 PackageInfoList return type failed");

        LegacyPackageManager legacy = (flags, user) -> {
            check(flags == 0x8000_0000 && user == 10, "32-bit sign bit flags altered");
            return oldSlice;
        };
        Method legacyMethod = PlatformApiReflection.installedPackagesMethod(LegacyPackageManager.class, false);
        check(PlatformApiReflection.installedPackages(legacyMethod, legacy, 0x8000_0000L, 10) == oldSlice,
                "legacy 32-bit flags failed");
    }

    private static void userSignatures() throws Throwable {
        List<Integer> expected = List.of(0, 10);
        SingleBooleanUsers single = excludeDying -> {
            check(excludeDying, "excludeDying not passed to 1-arg getUsers");
            return expected;
        };
        Method singleMethod = PlatformApiReflection.usersMethod(SingleBooleanUsers.class);
        check(PlatformApiReflection.users(singleMethod, single, true) == expected, "1-arg getUsers failed");

        ThreeBooleanUsers triple = (partial, dying, preCreated) -> {
            check(partial && dying && preCreated, "3-arg getUsers flags mismatch");
            return expected;
        };
        Method tripleMethod = PlatformApiReflection.usersMethod(ThreeBooleanUsers.class);
        check(PlatformApiReflection.users(tripleMethod, triple, true) == expected, "3-arg getUsers failed");
    }

    private static void failuresRemainFailures() throws Throwable {
        OldPackageManager failing = (flags, user) -> {
            throw new SecurityException("expected failure");
        };
        Method method = PlatformApiReflection.installedPackagesMethod(OldPackageManager.class, true);
        try {
            PlatformApiReflection.installedPackages(method, failing, 0, 0);
            throw new AssertionError("Expected SecurityException was swallowed");
        } catch (SecurityException expected) {
            check("expected failure".equals(expected.getMessage()), "wrong exception message");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
