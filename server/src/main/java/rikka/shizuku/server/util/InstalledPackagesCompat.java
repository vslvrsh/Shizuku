package rikka.shizuku.server.util;

import android.content.pm.PackageInfo;
import java.util.List;
import moe.shizuku.common.util.DiscoveryCompat;

public final class InstalledPackagesCompat {

    private InstalledPackagesCompat() {
    }

    public static List<PackageInfo> getInstalledPackagesNoThrow(long flags, int userId) {
        return DiscoveryCompat.getInstalledPackagesNoThrow(flags, userId);
    }

    public static List<PackageInfo> getInstalledPackages(long flags, int userId) throws ReflectiveOperationException {
        try {
            return DiscoveryCompat.getInstalledPackages(flags, userId);
        } catch (ReflectiveOperationException | RuntimeException | Error e) {
            throw e;
        } catch (Throwable tr) {
            throw new RuntimeException(tr);
        }
    }
}
