package com.leviclient.bedrock.manager;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class GameAppManager {

    public static class AppInfoItem {
        public final String packageName;
        public final String appName;
        public final String versionName;
        public final Drawable icon;
        public final boolean isRecommendedMinecraft;

        public AppInfoItem(String packageName, String appName, String versionName, Drawable icon, boolean isRecommendedMinecraft) {
            this.packageName = packageName;
            this.appName = appName;
            this.versionName = versionName;
            this.icon = icon;
            this.isRecommendedMinecraft = isRecommendedMinecraft;
        }
    }

    public static String getAppVersion(Context context, String packageName) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(packageName, 0);
            if (pi != null && pi.versionName != null && !pi.versionName.trim().isEmpty()) {
                return pi.versionName.trim();
            }
        } catch (Exception ignored) {
        }
        return "Chưa cài đặt";
    }

    public static List<AppInfoItem> getLaunchableApps(Context context) {
        PackageManager pm = context.getPackageManager();
        List<ApplicationInfo> installed = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        List<AppInfoItem> result = new ArrayList<AppInfoItem>();
        String selfPkg = context.getPackageName();

        for (ApplicationInfo info : installed) {
            if (info.packageName.equals(selfPkg)) continue;
            if (pm.getLaunchIntentForPackage(info.packageName) == null) continue;

            String label = pm.getApplicationLabel(info).toString();
            String pkgLower = info.packageName.toLowerCase();
            String labelLower = label.toLowerCase();
            boolean isMc = pkgLower.contains("minecraft")
                    || pkgLower.contains("mojang")
                    || pkgLower.contains("client")
                    || labelLower.contains("minecraft");
            String ver = getAppVersion(context, info.packageName);
            result.add(new AppInfoItem(info.packageName, label, ver, pm.getApplicationIcon(info), isMc));
        }

        Collections.sort(result, new Comparator<AppInfoItem>() {
            @Override
            public int compare(AppInfoItem a, AppInfoItem b) {
                if (a.isRecommendedMinecraft != b.isRecommendedMinecraft) {
                    return a.isRecommendedMinecraft ? -1 : 1;
                }
                return a.appName.compareToIgnoreCase(b.appName);
            }
        });
        return result;
    }

    public static boolean launchApp(Context context, String packageName) {
        Intent launch = context.getPackageManager().getLaunchIntentForPackage(packageName);
        if (launch == null) return false;
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(launch);
        return true;
    }
}
