package com.fix.cornerradius;

import android.content.Context;
import android.content.res.Resources;
import android.os.SystemClock;
import android.util.TypedValue;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class CornerRadiusHook implements IXposedHookLoadPackage {

    private static volatile XSharedPreferences prefs;
    private static volatile long lastReloadMs = 0L;

    private static volatile boolean screenEnabled = true;
    private static volatile boolean recentsEnabled = true;
    private static volatile boolean paddingEnabled = true;
    private static volatile float screenDp = 42f;
    private static volatile float recentsDp = 36f;
    private static volatile float paddingDp = 16f;

    private static volatile int idRadius = 0;
    private static volatile int idRadiusTop = 0;
    private static volatile int idRadiusBottom = 0;
    private static volatile int idContentPadding = 0;

    private static volatile int idSysUiPadStart = 0;
    private static volatile int idSysUiPadEnd = 0;
    private static volatile int idTaskCorner = 0;
    private static volatile int idEnforcedCorner = 0;
    private static volatile int idFolderCorner = 0;
    private static volatile int idDialogCorner = 0;
    private static volatile boolean extraIdsResolved = false;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        final String pkg = lpparam.packageName;
        if (!"android".equals(pkg)
                && !"com.android.systemui".equals(pkg)
                && !"com.android.launcher3".equals(pkg)) {
            return;
        }

        prefs = new XSharedPreferences("com.fix.cornerradius", "corner_prefs");
        prefs.makeWorldReadable();
        reloadPrefs(true);

        try {
            Resources sys = Resources.getSystem();
            idRadius = sys.getIdentifier("rounded_corner_radius", "dimen", "android");
            idRadiusTop = sys.getIdentifier("rounded_corner_radius_top", "dimen", "android");
            idRadiusBottom = sys.getIdentifier("rounded_corner_radius_bottom", "dimen", "android");
            idContentPadding = sys.getIdentifier("rounded_corner_content_padding", "dimen", "android");
            idDialogCorner = sys.getIdentifier("config_dialogCornerRadius", "dimen", "android");

            XposedHelpers.findAndHookMethod(
                Resources.class,
                "getDimensionPixelSize",
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        int id = (int) param.args[0];
                        if (id == 0) return;
                        reloadPrefs(false);
                        Resources res = (Resources) param.thisObject;
                        resolveExtraIds(res, pkg);

                        if (screenEnabled && (id == idRadius || id == idRadiusTop || id == idRadiusBottom)) {
                            param.setResult(dpToPx(res, screenDp));
                        } else if (recentsEnabled && (id == idTaskCorner || id == idEnforcedCorner
                                || id == idFolderCorner || id == idDialogCorner)) {
                            param.setResult(dpToPx(res, recentsDp));
                        } else if (paddingEnabled && (id == idContentPadding
                                || id == idSysUiPadStart || id == idSysUiPadEnd)) {
                            int current = (int) param.getResult();
                            int target = dpToPx(res, paddingDp);
                            if (target > current) {
                                param.setResult(target);
                            }
                        }
                    }
                }
            );

            XposedHelpers.findAndHookMethod(
                Resources.class,
                "getDimension",
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        int id = (int) param.args[0];
                        if (id == 0) return;
                        reloadPrefs(false);
                        Resources res = (Resources) param.thisObject;
                        resolveExtraIds(res, pkg);

                        if (screenEnabled && (id == idRadius || id == idRadiusTop || id == idRadiusBottom)) {
                            param.setResult(dpToPxFloat(res, screenDp));
                        } else if (recentsEnabled && (id == idTaskCorner || id == idEnforcedCorner
                                || id == idFolderCorner || id == idDialogCorner)) {
                            param.setResult(dpToPxFloat(res, recentsDp));
                        }
                    }
                }
            );
        } catch (Throwable t) {
            XposedBridge.log("CornerRadiusHook Resources error: " + t);
        }

        try {
            Class<?> sdu = XposedHelpers.findClass(
                "com.android.internal.policy.ScreenDecorationsUtils",
                lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(
                sdu,
                "getWindowCornerRadius",
                Context.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        reloadPrefs(false);
                        if (!recentsEnabled) return;
                        Context ctx = (Context) param.args[0];
                        if (ctx != null) {
                            param.setResult(dpToPxFloat(ctx.getResources(), recentsDp));
                        }
                    }
                }
            );
            XposedHelpers.findAndHookMethod(
                sdu,
                "supportsRoundedCornersOnWindows",
                Resources.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        reloadPrefs(false);
                        if (recentsEnabled) {
                            param.setResult(true);
                        }
                    }
                }
            );
        } catch (Throwable t) {
            XposedBridge.log("CornerRadiusHook ScreenDecorationsUtils error: " + t);
        }
    }

    private static void reloadPrefs(boolean force) {
        if (prefs == null) return;
        long now = SystemClock.uptimeMillis();
        if (!force && now - lastReloadMs < 2000L) return;
        lastReloadMs = now;
        prefs.reload();
        screenEnabled = prefs.getBoolean("screen_enabled", true);
        recentsEnabled = prefs.getBoolean("recents_enabled", true);
        paddingEnabled = prefs.getBoolean("padding_enabled", true);
        screenDp = prefs.getFloat("screen_dp", 42f);
        recentsDp = prefs.getFloat("recents_dp", 36f);
        paddingDp = prefs.getFloat("padding_dp", 16f);
    }

    private static void resolveExtraIds(Resources res, String pkg) {
        if (extraIdsResolved) return;
        if ("com.android.systemui".equals(pkg)) {
            int s = res.getIdentifier("status_bar_padding_start", "dimen", "com.android.systemui");
            int e = res.getIdentifier("status_bar_padding_end", "dimen", "com.android.systemui");
            if (s != 0 || e != 0) {
                idSysUiPadStart = s;
                idSysUiPadEnd = e;
                extraIdsResolved = true;
            }
        } else if ("com.android.launcher3".equals(pkg)) {
            int task = res.getIdentifier("task_corner_radius", "dimen", "com.android.launcher3");
            int enforced = res.getIdentifier("enforced_rounded_corner_max_radius", "dimen", "com.android.launcher3");
            int folder = res.getIdentifier("folder_content_corner_radius", "dimen", "com.android.launcher3");
            if (task != 0 || enforced != 0 || folder != 0) {
                idTaskCorner = task;
                idEnforcedCorner = enforced;
                idFolderCorner = folder;
                extraIdsResolved = true;
            }
        } else {
            extraIdsResolved = true;
        }
    }

    private static int dpToPx(Resources res, float dp) {
        return Math.round(dpToPxFloat(res, dp));
    }

    private static float dpToPxFloat(Resources res, float dp) {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, dp, res.getDisplayMetrics()
        );
    }
}
