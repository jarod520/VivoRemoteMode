package io.github.vivoremotemode;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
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
                            installIconSizing(lp.classLoader, context.getResources());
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
    private static void installIconSizing(ClassLoader loader, Resources resources) {
        try {
            Class<?> item = XposedHelpers.findClass(
                "com.vivo.remotecontrol.entiy.FunctionItem", loader);
            final int size = Math.round(18f * resources.getDisplayMetrics().density);
            XposedHelpers.findAndHookMethod(item, "getStateListDrawable",
                new XC_MethodHook() {
                    private boolean logged;
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        if (p.hasThrowable() || !(p.getResult() instanceof StateListDrawable)) return;
                        try {
                            if (!"touch_mode".equals(XposedHelpers.callMethod(p.thisObject, "getCmd"))) return;
                            StateListDrawable original = (StateListDrawable) p.getResult();
                            Drawable.ConstantState state = original.getConstantState();
                            Drawable source = state == null ? original : state.newDrawable(resources).mutate();
                            source.setState(original.getState());
                            source.setLevel(original.getLevel());
                            StateListDrawable result = new StateListDrawable();
                            result.addState(new int[0], new SizedIcon(source, size));
                            result.setState(original.getState());
                            result.setLevel(original.getLevel());
                            p.setResult(result);
                            if (!logged) {
                                logged = true;
                                XposedBridge.log(TAG + "Mode drawable: " + original.getIntrinsicWidth()
                                    + "x" + original.getIntrinsicHeight() + " -> " + size + "x" + size);
                            }
                        } catch (Throwable t) { XposedBridge.log(TAG + t); }
                    }
                });
            XposedBridge.log(TAG + "Native mode drawable sizing installed");
        } catch (Throwable t) { XposedBridge.log(TAG + t); }
    }

    // Preserve the original stateful drawable and tint, but shrink its intrinsic
    // size and actual rendered pixels even when the ImageView uses CENTER.
    private static final class SizedIcon extends InsetDrawable {
        private final int size;

        SizedIcon(Drawable drawable, int size) {
            super(drawable, 0);
            this.size = size;
        }

        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public int getMinimumWidth() { return size; }
        @Override public int getMinimumHeight() { return size; }

        @Override protected void onBoundsChange(Rect bounds) {
            Drawable child = getDrawable();
            if (child == null) return;
            child.setBounds(0, 0, Math.max(1, child.getIntrinsicWidth()),
                Math.max(1, child.getIntrinsicHeight()));
        }

        @Override public void draw(Canvas canvas) {
            Drawable child = getDrawable();
            Rect bounds = getBounds();
            if (child == null || bounds.isEmpty()) return;
            int w = Math.max(1, child.getIntrinsicWidth());
            int h = Math.max(1, child.getIntrinsicHeight());
            child.setBounds(0, 0, w, h);
            float scale = Math.min((float) bounds.width() / w, (float) bounds.height() / h);
            int saved = canvas.save();
            try {
                canvas.translate(bounds.left + (bounds.width() - w * scale) / 2f,
                    bounds.top + (bounds.height() - h * scale) / 2f);
                canvas.scale(scale, scale);
                child.draw(canvas);
            } finally {
                canvas.restoreToCount(saved);
            }
        }
    }
}
