# CornerRadiusFix (LSPosed Module for LineageOS 23.2 GSI)

Hooks `android.content.res.Resources.getDimensionPixelSize(int)` to enforce a very round screen corner radius (`42dp`) and matching status bar padding (`16dp`) on Android 16 / LineageOS 23.2 GSIs.

## Build
- **GitHub Actions:** Push this repo to GitHub and download `CornerRadiusFix-APK` from the **Actions** tab.
- **Local:** Run `gradle assembleRelease` (JDK 17 + Android SDK 36).

## Install
1. Install the compiled APK on your device.
2. Open **Vector (LSPosed)** -> **Modules** -> enable **Corner Radius Fix**.
3. Ensure **System Framework (`android`)** and **System UI (`com.android.systemui`)** are checked in scope.
4. Soft reboot / reboot.
