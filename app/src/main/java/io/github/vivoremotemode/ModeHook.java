package io.github.vivoremotemode;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.util.Log;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class ModeHook implements IXposedHookLoadPackage {
    private static final String TARGET = "com.vivo.remotecontrol";
    private static final long VERSION = 70024;
    private static final String TAG = "[VivoRemoteMode] ";
    private static boolean installed;

    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (!TARGET.equals(lp.packageName) || !TARGET.equals(lp.processName)) return;
        try {
            XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class,
                new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        if (p.hasThrowable()) return;
                        Context context = (Context) p.args[0];
                        if (!TARGET.equals(context.getPackageName())) return;
                        try {
                            PackageInfo info = context.getPackageManager().getPackageInfo(TARGET, 0);
                            if (info.getLongVersionCode() != VERSION || !"7.0.0.24".equals(info.versionName)) {
                                XposedBridge.log(TAG + "Unsupported version: " + info.versionName);
                                return;
                            }
                            install();
                            installIconSizing();
                        } catch (Throwable t) { XposedBridge.log(TAG + t); }
                    }
                });
        } catch (Throwable t) { XposedBridge.log(TAG + t); }
    }

    private static synchronized void install() {
        if (installed) return;
        XposedHelpers.findAndHookMethod(Resources.class, "getStringArray", int.class,
            new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable() || !(p.getResult() instanceof String[])) return;
                    int id = (Integer) p.args[0];
                    String expected;
                    switch (id) {
                        case 0x7f030044: expected = "function"; break;
                        case 0x7f030046: expected = "function_phone"; break;
                        case 0x7f030047: expected = "mac_function"; break;
                        default: return;
                    }
                    try {
                        Resources res = (Resources) p.thisObject;
                        if (!TARGET.equals(res.getResourcePackageName(id)) ||
                            !expected.equals(res.getResourceEntryName(id))) return;
                        String[] original = (String[]) p.getResult();
                        String[] patched = MenuPatch.restore(original);
                        if (patched != original) p.setResult(patched);
                    } catch (Throwable t) { XposedBridge.log(TAG + t); }
                }
            });
        installed = true;
        XposedBridge.log(TAG + "Native touch_mode menu hook installed for 7.0.0.24");
    }
    private static void installIconSizing() {
        try {
            // W0(Context,int,int) builds the native StateListDrawable from
            // Context.getDrawable(id). Resize the four bitmap resources before
            // they enter that state list, so cloning cannot discard the size.
            XC_MethodHook resize = new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable() || !(p.getResult() instanceof BitmapDrawable)) return;
                    int id = (Integer) p.args[0];
                    String expected;
                    switch (id) {
                        case 0x7f0d0037: expected = "ic_mouse_mode"; break;
                        case 0x7f0d0038: expected = "ic_mouse_mode_pressed"; break;
                        case 0x7f0d006a: expected = "ic_touch_mode"; break;
                        case 0x7f0d006b: expected = "ic_touch_mode_pressed"; break;
                        default: return;
                    }
                    try {
                        Resources res = (Resources) p.thisObject;
                        if (!TARGET.equals(res.getResourcePackageName(id)) ||
                            !expected.equals(res.getResourceEntryName(id))) return;
                        BitmapDrawable original = (BitmapDrawable) p.getResult();
                        int size = Math.max(1, Math.round(18f * res.getDisplayMetrics().density));
                        if (original.getIntrinsicWidth() == size && original.getIntrinsicHeight() == size) return;
                        Bitmap source = original.getBitmap();
                        if (source == null || source.isRecycled()) return;
                        Bitmap scaled = Bitmap.createScaledBitmap(source, size, size, true);
                        if (scaled == source) {
                            scaled = source.copy(Bitmap.Config.ARGB_8888, false);
                            if (scaled == null) return;
                        }
                        scaled.setDensity(res.getDisplayMetrics().densityDpi);
                        BitmapDrawable result = new BitmapDrawable(res, scaled);
                        result.setFilterBitmap(true);
                        result.setAlpha(original.getAlpha());
                        p.setResult(result);
                        String message = expected + ": " + original.getIntrinsicWidth() + "x"
                            + original.getIntrinsicHeight() + " -> " + result.getIntrinsicWidth()
                            + "x" + result.getIntrinsicHeight() + " px (18dp)";
                        Log.i("VivoRemoteMode", message);
                        XposedBridge.log(TAG + message);
                    } catch (Throwable t) { XposedBridge.log(TAG + t); }
                }
            };
            XposedHelpers.findAndHookMethod(Resources.class, "getDrawable",
                int.class, Resources.Theme.class, resize);
            XposedHelpers.findAndHookMethod(Resources.class, "getDrawableForDensity",
                int.class, int.class, Resources.Theme.class, resize);
            XposedBridge.log(TAG + "v0.1.3 resource bitmap sizing installed");
        } catch (Throwable t) { XposedBridge.log(TAG + t); }
    }
}
