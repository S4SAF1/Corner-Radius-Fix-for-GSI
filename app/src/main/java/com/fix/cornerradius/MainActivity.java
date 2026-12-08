package com.fix.cornerradius;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

public class MainActivity extends AppCompatActivity {

    public static final String PREFS_NAME = "corner_prefs";
    public static final String KEY_SCREEN_EN = "screen_enabled";
    public static final String KEY_RECENTS_EN = "recents_enabled";
    public static final String KEY_PADDING_EN = "padding_enabled";
    public static final String KEY_SCREEN_DP = "screen_dp";
    public static final String KEY_RECENTS_DP = "recents_dp";
    public static final String KEY_PADDING_DP = "padding_dp";
    private static final String KEY_V7_RESET = "v7_migrated";

    private SharedPreferences prefs;
    private boolean worldReadableOk = true;

    private MaterialCardView cardPreview;
    private TextView tvPreviewValues, tvScreenValue, tvRecentsValue, tvPaddingValue, tvStatusSub;
    private MaterialSwitch switchScreen, switchRecents, switchPadding;
    private Slider sliderScreen, sliderRecents, sliderPadding;

    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        try {
            prefs = getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE);
        } catch (SecurityException e) {
            worldReadableOk = false;
            prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        }

        if (!prefs.getBoolean(KEY_V7_RESET, false)) {
            prefs.edit()
                .putFloat(KEY_SCREEN_DP, 24f)
                .putFloat(KEY_RECENTS_DP, 20f)
                .putFloat(KEY_PADDING_DP, 12f)
                .putBoolean(KEY_V7_RESET, true)
                .apply();
        }

        cardPreview = findViewById(R.id.cardPreview);
        tvPreviewValues = findViewById(R.id.tvPreviewValues);
        tvScreenValue = findViewById(R.id.tvScreenValue);
        tvRecentsValue = findViewById(R.id.tvRecentsValue);
        tvPaddingValue = findViewById(R.id.tvPaddingValue);
        tvStatusSub = findViewById(R.id.tvStatusSub);

        switchScreen = findViewById(R.id.switchScreen);
        switchRecents = findViewById(R.id.switchRecents);
        switchPadding = findViewById(R.id.switchPadding);

        sliderScreen = findViewById(R.id.sliderScreen);
        sliderRecents = findViewById(R.id.sliderRecents);
        sliderPadding = findViewById(R.id.sliderPadding);

        if (!worldReadableOk) {
            tvStatusSub.setText("Module not active in Vector/LSPosed yet. Enable it in Vector (System Framework, System UI, Trebuchet) and reboot.");
        }

        loadState();
        bindListeners();
    }

    private void loadState() {
        switchScreen.setChecked(prefs.getBoolean(KEY_SCREEN_EN, true));
        switchRecents.setChecked(prefs.getBoolean(KEY_RECENTS_EN, true));
        switchPadding.setChecked(prefs.getBoolean(KEY_PADDING_EN, true));

        sliderScreen.setValue(clamp(prefs.getFloat(KEY_SCREEN_DP, 24f), 0f, 48f));
        sliderRecents.setValue(clamp(prefs.getFloat(KEY_RECENTS_DP, 20f), 0f, 40f));
        sliderPadding.setValue(clamp(prefs.getFloat(KEY_PADDING_DP, 12f), 0f, 32f));

        updateUiLabels();
    }

    private float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, Math.round(val)));
    }

    private void bindListeners() {
        switchScreen.setOnCheckedChangeListener((b, c) -> {
            prefs.edit().putBoolean(KEY_SCREEN_EN, c).apply();
            updateUiLabels();
        });
        switchRecents.setOnCheckedChangeListener((b, c) -> {
            prefs.edit().putBoolean(KEY_RECENTS_EN, c).apply();
            updateUiLabels();
        });
        switchPadding.setOnCheckedChangeListener((b, c) -> {
            prefs.edit().putBoolean(KEY_PADDING_EN, c).apply();
            updateUiLabels();
        });

        sliderScreen.addOnChangeListener((s, v, fromUser) -> {
            if (fromUser) prefs.edit().putFloat(KEY_SCREEN_DP, v).apply();
            updateUiLabels();
        });
        sliderRecents.addOnChangeListener((s, v, fromUser) -> {
            if (fromUser) prefs.edit().putFloat(KEY_RECENTS_DP, v).apply();
            updateUiLabels();
        });
        sliderPadding.addOnChangeListener((s, v, fromUser) -> {
            if (fromUser) prefs.edit().putFloat(KEY_PADDING_DP, v).apply();
            updateUiLabels();
        });

        findViewById(R.id.chipDefault).setOnClickListener(v -> applyPreset(0f, 0f, 4f));
        findViewById(R.id.chipRound).setOnClickListener(v -> applyPreset(14f, 14f, 8f));
        findViewById(R.id.chipVeryRound).setOnClickListener(v -> applyPreset(24f, 20f, 12f));
        findViewById(R.id.chipUltra).setOnClickListener(v -> applyPreset(32f, 28f, 16f));

        MaterialButton btnRestartUi = findViewById(R.id.btnRestartUi);
        MaterialButton btnReboot = findViewById(R.id.btnReboot);

        btnRestartUi.setOnClickListener(v -> runRootCmd(
            "am force-stop com.android.launcher3 2>/dev/null; "
            + "pkill -9 -f com.android.systemui 2>/dev/null || killall com.android.systemui 2>/dev/null; "
            + "true",
            "Restarted SystemUI & Trebuchet"
        ));
        btnReboot.setOnClickListener(v -> runRootCmd(
            "svc power reboot || /system/bin/reboot || reboot",
            "Rebooting..."
        ));
    }

    private void applyPreset(float screen, float recents, float pad) {
        sliderScreen.setValue(screen);
        sliderRecents.setValue(recents);
        sliderPadding.setValue(pad);
        prefs.edit()
            .putFloat(KEY_SCREEN_DP, screen)
            .putFloat(KEY_RECENTS_DP, recents)
            .putFloat(KEY_PADDING_DP, pad)
            .apply();
        updateUiLabels();
    }

    private void updateUiLabels() {
        int s = Math.round(sliderScreen.getValue());
        int r = Math.round(sliderRecents.getValue());
        int p = Math.round(sliderPadding.getValue());

        tvScreenValue.setText(switchScreen.isChecked() ? s + " dp" : "Disabled");
        tvRecentsValue.setText(switchRecents.isChecked() ? r + " dp" : "Disabled");
        tvPaddingValue.setText(switchPadding.isChecked() ? p + " dp" : "Disabled");
        tvPreviewValues.setText("Screen: " + s + "dp  •  Trebuchet/Recents: " + r + "dp  •  Pad: " + p + "dp");

        float radiusPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            switchScreen.isChecked() ? s : 12f,
            getResources().getDisplayMetrics()
        );
        cardPreview.setRadius(radiusPx);
    }

    private void runRootCmd(String cmd, String successMsg) {
        new Thread(() -> {
            try {
                Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
                int code = p.waitFor();
                runOnUiThread(() -> Toast.makeText(
                    this,
                    code == 0 ? successMsg : "Root denied (grant su in KernelSU)",
                    Toast.LENGTH_SHORT
                ).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(
                    this,
                    "Failed: " + e.getMessage(),
                    Toast.LENGTH_SHORT
                ).show());
            }
        }).start();
    }
}
