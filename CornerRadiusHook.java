package com.fix.cornerradius;

import android.content.Context;
import android.graphics.Outline;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.View;

import java.util.HashSet;
import java.util.Set;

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
    private static volatile float screenDp = 24f;
    private static volatile float recentsDp = 20f;
    private static volatile float paddingDp = 12f;

    private static final Set<Integer> screenIds = new HashSet<>();
    private static final Set<Integer> recentsIds = new HashSet<>();
    private static final Set<Integer> paddingIds = new HashSet<>();
    private static volatile boolean extraIdsResolved = false;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        final String pkg = lpparam.packageName;
        if (!"android".equals(pkg)
                && !"com.android.systemui".equals(pkg)
                && !"com.android.launcher3".equals(pkg)
                && !"org.lineageos.trebuchet".equals(pkg)) {
            return;
        }

        XposedBridge.log("CornerRadiusHook loaded in: " + pkg);
        prefs = new XSharedPreferences("com.fix.cornerradius", "corner_prefs");
        prefs.makeWorldReadable();
        reloadPrefs(true);

        try {
            Resources sys = Resources.getSystem();
            addId(screenIds, sys, "rounded_corner_radius", "android");
            addId(screenIds, sys, "rounded_corner_radius_top", "android");
            addId(screenIds, sys, "rounded_corner_radius_bottom", "android");
            addId(paddingIds, sys, "rounded_corner_content_padding", "android");
            addId(recentsIds, sys, "config_dialogCornerRadius", "android");
            addId(recentsIds, sys, "config_bottomDialogCornerRadius", "android");

            XposedHelpers.findAndHookMethod(
                Resources.class,
                "getDimensionPixelSize",
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        int id = (int) param.args[0];
                        if (id == 0) return;
                        Resources res = (Resources) param.thisObject;
                        resolveExtraIds(res, pkg);
                        Integer override = getIntOverride(res, id, (int) param.getResult());
                        if (override != null) param.setResult(override);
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
                        Resources res = (Resources) param.thisObject;
                        resolveExtraIds(res, pkg);
                        Float override = getFloatOverride(res, id, (float) param.getResult());
                        if (override != null) param.setResult(override);
                    }
                }
            );

            XposedHelpers.findAndHookMethod(
                TypedArray.class,
                "getDimensionPixelSize",
                int.class,
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        TypedArray ta = (TypedArray) param.thisObject;
                        int idx = (int) param.args[0];
                        int id = ta.getResourceId(idx, 0);
                        if (id == 0) return;
                        Resources res = ta.getResources();
                        resolveExtraIds(res, pkg);
                        Integer override = getIntOverride(res, id, (int) param.getResult());
                        if (override != null) param.setResult(override);
                    }
                }
            );

            XposedHelpers.findAndHookMethod(
                TypedArray.class,
                "getDimension",
                int.class,
                float.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        TypedArray ta = (TypedArray) param.thisObject;
                        int idx = (int) param.args[0];
                        int id = ta.getResourceId(idx, 0);
                        if (id == 0) return;
                        Resources res = ta.getResources();
                        resolveExtraIds(res, pkg);
                        Float override = getFloatOverride(res, id, (float) param.getResult());
                        if (override != null) param.setResult(override);
                    }
                }
            );
        } catch (Throwable t) {
            XposedBridge.log("CornerRadiusHook Resources/TypedArray error: " + t);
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
                        if (recentsEnabled) param.setResult(true);
                    }
                }
            );
        } catch (Throwable t) {
            XposedBridge.log("CornerRadiusHook ScreenDecorationsUtils error: " + t);
        }

        if ("com.android.launcher3".equals(pkg) || "org.lineageos.trebuchet".equals(pkg)) {
            hookLauncherClasses(lpparam.classLoader);
        }
    }

    private static void hookLauncherClasses(ClassLoader cl) {

        // 5. Universal Outline.setRoundRect hook for large Trebuchet containers (App Drawer, Home hold, Recents)
        try {
            XposedHelpers.findAndHookMethod(
                Outline.class,
                "setRoundRect",
                int.class, int.class, int.class, int.class, float.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        reloadPrefs(false);
                        if (!recentsEnabled) return;
                        int w = (int) param.args[2] - (int) param.args[0];
                        int h = (int) param.args[3] - (int) param.args[1];
                        float cur = (float) param.args[4];
                        if (w >= 300 && h >= 300 && cur > 0f) {
                            float density = Resources.getSystem().getDisplayMetrics().density;
                            param.args[4] = recentsDp * density;
                        }
                    }
                }
            );
        } catch (Throwable t) {
            XposedBridge.log("CornerRadiusHook Outline error: " + t);
        }

        // 1. Themes.getDialogCornerRadius(Context) -> controls App Drawer sheet, long-press menu, and home screen hold
        try {
            Class<?> themes = XposedHelpers.findClassIfExists("com.android.launcher3.util.Themes", cl);
            if (themes != null) {
                XposedBridge.hookAllMethods(themes, "getDialogCornerRadius", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        reloadPrefs(false);
                        if (!recentsEnabled || param.args.length == 0) return;
                        if (param.args[0] instanceof Context) {
                            param.setResult(dpToPxFloat(((Context) param.args[0]).getResources(), recentsDp));
                        }
                    }
                });
            }
        } catch (Throwable t) {
            XposedBridge.log("CornerRadiusHook Themes error: " + t);
        }

        // 2. ActivityAllAppsContainerView -> force mBottomSheetCornerRadii directly
        try {
            Class<?> allApps = XposedHelpers.findClassIfExists(
                "com.android.launcher3.allapps.ActivityAllAppsContainerView", cl
            );
            if (allApps != null) {
                XposedBridge.hookAllMethods(allApps, "onFinishInflate", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        reloadPrefs(false);
                        if (!recentsEnabled) return;
                        View v = (View) param.thisObject;
                        float r = dpToPxFloat(v.getResources(), recentsDp);
                        try {
                            XposedHelpers.setObjectField(v, "mBottomSheetCornerRadii",
                                new float[]{r, r, r, r, r, r, r, r});
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable t) {
            XposedBridge.log("CornerRadiusHook AllApps error: " + t);
        }

        // 3. TaskThumbnailView.setCornerRadius(float) -> Recents cards
        String[] thumbClasses = {
            "com.android.quickstep.views.TaskThumbnailView",
            "com.android.quickstep.views.TaskThumbnailViewDeprecated",
            "com.android.quickstep.task.thumbnail.TaskThumbnailView"
        };
        for (String clsName : thumbClasses) {
            try {
                Class<?> ttv = XposedHelpers.findClassIfExists(clsName, cl);
                if (ttv != null) {
                    XposedBridge.hookAllMethods(ttv, "setCornerRadius", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            reloadPrefs(false);
                            if (!recentsEnabled || param.args.length == 0) return;
                            if (param.args[0] instanceof Float && param.thisObject instanceof View) {
                                float r = dpToPxFloat(((View) param.thisObject).getResources(), recentsDp);
                                param.args[0] = r;
                            }
                        }
                    });
                }
            } catch (Throwable t) {
                XposedBridge.log("CornerRadiusHook " + clsName + " error: " + t);
            }
        }

        // 4. QuickStepContract & TaskCornerRadius
        try {
            Class<?> qsc = XposedHelpers.findClassIfExists(
                "com.android.systemui.shared.system.QuickStepContract", cl
            );
            if (qsc != null) {
                XposedBridge.hookAllMethods(qsc, "getWindowCornerRadius", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        reloadPrefs(false);
                        if (!recentsEnabled || param.args.length == 0) return;
                        if (param.args[0] instanceof Context) {
                            param.setResult(dpToPxFloat(((Context) param.args[0]).getResources(), recentsDp));
                        } else if (param.args[0] instanceof Resources) {
                            param.setResult(dpToPxFloat((Resources) param.args[0], recentsDp));
                        }
                    }
                });
                XposedBridge.hookAllMethods(qsc, "supportsRoundedCornersOnWindows", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        reloadPrefs(false);
                        if (recentsEnabled) param.setResult(true);
                    }
                });
            }
        } catch (Throwable t) {
            XposedBridge.log("CornerRadiusHook QuickStepContract error: " + t);
        }

        try {
            Class<?> tcr = XposedHelpers.findClassIfExists(
                "com.android.quickstep.util.TaskCornerRadius", cl
            );
            if (tcr != null) {
                XposedBridge.hookAllMethods(tcr, "get", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        reloadPrefs(false);
                        if (!recentsEnabled || param.args.length == 0) return;
                        if (param.args[0] instanceof Context) {
                            param.setResult(dpToPxFloat(((Context) param.args[0]).getResources(), recentsDp));
                        }
                    }
                });
            }
        } catch (Throwable t) {
            XposedBridge.log("CornerRadiusHook TaskCornerRadius error: " + t);
        }
    }

    private static Integer getIntOverride(Resources res, int id, int current) {
        reloadPrefs(false);
        if (screenEnabled && screenIds.contains(id)) {
            return dpToPx(res, screenDp);
        }
        if (recentsEnabled && recentsIds.contains(id)) {
            return dpToPx(res, recentsDp);
        }
        if (paddingEnabled && paddingIds.contains(id)) {
            int target = dpToPx(res, paddingDp);
            if (target > current) return target;
        }
        return null;
    }

    private static Float getFloatOverride(Resources res, int id, float current) {
        reloadPrefs(false);
        if (screenEnabled && screenIds.contains(id)) {
            return dpToPxFloat(res, screenDp);
        }
        if (recentsEnabled && recentsIds.contains(id)) {
            return dpToPxFloat(res, recentsDp);
        }
        return null;
    }

    private static void addId(Set<Integer> set, Resources res, String name, String pkg) {
        int id = res.getIdentifier(name, "dimen", pkg);
        if (id != 0) set.add(id);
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
        screenDp = prefs.getFloat("screen_dp", 24f);
        recentsDp = prefs.getFloat("recents_dp", 20f);
        paddingDp = prefs.getFloat("padding_dp", 12f);
    }

    private static void resolveExtraIds(Resources res, String pkg) {
        if (extraIdsResolved) return;
        if ("com.android.systemui".equals(pkg)) {
            addId(paddingIds, res, "status_bar_padding_start", pkg);
            addId(paddingIds, res, "status_bar_padding_end", pkg);
            if (!paddingIds.isEmpty()) extraIdsResolved = true;
        } else if ("com.android.launcher3".equals(pkg) || "org.lineageos.trebuchet".equals(pkg)) {
            String[] names = {
                "task_corner_radius",
                "task_corner_radius_small",
                "task_corner_radius_override",
                "enforced_rounded_corner_max_radius",
                "folder_content_corner_radius",
                "overview_grid_focus_corner_radius",
                "all_apps_bottom_sheet_corner_radius",
                "bottom_sheet_corner_radius",
                "spring_loaded_panel_border_radius"
            };
            for (String n : names) {
                addId(recentsIds, res, n, pkg);
            }
            if (!recentsIds.isEmpty()) extraIdsResolved = true;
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
