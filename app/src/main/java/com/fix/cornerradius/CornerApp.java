package com.fix.cornerradius;

import android.app.Application;
import com.google.android.material.color.DynamicColors;

public class CornerApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        DynamicColors.applyToActivitiesIfAvailable(this);
    }
}
