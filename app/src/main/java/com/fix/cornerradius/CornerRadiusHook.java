package com.fix.cornerradius;

import android.content.res.Resources;
import android.util.TypedValue;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class CornerRadiusHook implements IXposedHookLoadPackage {

    // Adjust these dp values to taste (42dp = very round)
    private static final float CORNER_RADIUS_DP = 42f;
    private static final float CONTENT_PADDING_DP = 16f;

    private static volatile int idRadius = 0;
    private static volatile int idRadiusTop = 0;
    private static volatile int idRadiusBottom = 0;
    private static volatile int idContentPadding = 0;
    private static volatile int idSysUiPadStart = 0;
    private static volatile int idSysUiPadEnd = 0;
    private static volatile boolean hooked = false;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"android".equals(lpparam.packageName) && !"com.android.systemui".equals(lpparam.packageName)) {
            return;
        }
        if (hooked) return;
        hooked = true;

        try {
            Resources sys = Resources.getSystem();
            idRadius = sys.getIdentifier("rounded_corner_radius", "dimen", "android");
            idRadiusTop = sys.getIdentifier("rounded_corner_radius_top", "dimen", "android");
            idRadiusBottom = sys.getIdentifier("rounded_corner_radius_bottom", "dimen", "android");
            idContentPadding = sys.getIdentifier("rounded_corner_content_padding", "dimen", "android");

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
                        resolveSystemUiIds(res);

                        if (id == idRadius || id == idRadiusTop || id == idRadiusBottom) {
                            param.setResult(dpToPx(res, CORNER_RADIUS_DP));
                        } else if (id == idContentPadding || id == idSysUiPadStart || id == idSysUiPadEnd) {
                            int current = (int) param.getResult();
                            int target = dpToPx(res, CONTENT_PADDING_DP);
                            if (target > current) {
                                param.setResult(target);
                            }
                        }
                    }
                }
            );
        } catch (Throwable t) {
            XposedBridge.log("CornerRadiusHook error: " + t);
        }
    }

    private static void resolveSystemUiIds(Resources res) {
        if (idSysUiPadStart == 0) {
            idSysUiPadStart = res.getIdentifier("status_bar_padding_start", "dimen", "com.android.systemui");
        }
        if (idSysUiPadEnd == 0) {
            idSysUiPadEnd = res.getIdentifier("status_bar_padding_end", "dimen", "com.android.systemui");
        }
    }

    private static int dpToPx(Resources res, float dp) {
        return Math.round(TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, dp, res.getDisplayMetrics()
        ));
    }
}
