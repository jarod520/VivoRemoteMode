package io.github.vivoremotemode;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.res.Resources;
import android.view.ViewGroup;
import android.widget.ImageView;
import java.util.List;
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
                            installIconSizing(lp.classLoader);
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
    private static void installIconSizing(ClassLoader loader) {
        try {
            Class<?> adapter = XposedHelpers.findClass(
                "com.vivo.remotecontrol.ui.remotecontrol.control.functionselect.FunctionSelectAdapter", loader);
            Class<?> holder = XposedHelpers.findClass(
                "androidx.recyclerview.widget.RecyclerView$ViewHolder", loader);
            XposedHelpers.findAndHookMethod(adapter, "onBindViewHolder", holder, int.class,
                new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        if (p.hasThrowable()) return;
                        try {
                            List<?> items = (List<?>) XposedHelpers.getObjectField(p.thisObject, "a");
                            int position = (Integer) p.args[1];
                            if (items == null || position < 0 || position >= items.size()) return;
                            Object item = items.get(position);
                            boolean mode = "touch_mode".equals(XposedHelpers.callMethod(item, "getCmd"));
                            ImageView icon = (ImageView) XposedHelpers.getObjectField(p.args[0], "mNameIv");
                            if (icon == null) return;
                            ViewGroup.LayoutParams params = icon.getLayoutParams();
                            if (params == null) return;
                            // The original layout uses wrap_content. Restore it when a holder
                            // is recycled for a different menu item.
                            if (mode) {
                                int size = Math.round(18f * icon.getResources().getDisplayMetrics().density);
                                if (params.width != size || params.height != size) {
                                    params.width = size;
                                    params.height = size;
                                    icon.setLayoutParams(params);
                                }
                                XposedHelpers.setAdditionalInstanceField(icon, "vrmIconSized", Boolean.TRUE);
                            } else if (Boolean.TRUE.equals(XposedHelpers.removeAdditionalInstanceField(icon, "vrmIconSized"))) {
                                params.width = ViewGroup.LayoutParams.WRAP_CONTENT;
                                params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                                icon.setLayoutParams(params);
                            }
                        } catch (Throwable t) { XposedBridge.log(TAG + t); }
                    }
                });
            XposedBridge.log(TAG + "Mode menu icon sizing installed");
        } catch (Throwable t) { XposedBridge.log(TAG + t); }
    }
}
