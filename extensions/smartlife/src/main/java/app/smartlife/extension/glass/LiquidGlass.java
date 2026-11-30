/*
 * Liquid glass navigation bar for SmartLife.
 *
 * Adapted from the "Liquid Glass bottom bar" patch of nich87-patches
 * (https://github.com/Nich87/nich87-patches, GPLv3). The Apple Music mini-player parts are
 * not ported; the tab bar is a TabWidget instead of a BottomNavigationView, and the backdrop
 * comes from GlassBackdropLayout instead of Apple Music's BlurTarget.
 */
package app.smartlife.extension.glass;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.os.Build;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.TabWidget;

import app.smartlife.extension.SmartLifeSettings;

public final class LiquidGlass {
    static final String TAG = "SmartLifeLiquidGlass";
    /** Fallback ink when no tab label color can be read (SmartLife's brand blue). */
    static final int ACTIVE_LIGHT = 0xff207cff;
    static final int ACTIVE_DARK = 0xff4a95ff;

    /** Bool resource the "Liquid glass navigation bar" patch adds; kept in sync with the patch. */
    private static final String PATCHED_MARKER = "smartlife_patches_liquid_glass";

    private LiquidGlass() {}

    /**
     * Whether the "Liquid glass navigation bar" patch is applied. Read from a resource the patch
     * adds, so it does not depend on the home screen having been created in this process.
     */
    public static boolean isPatched(Context context) {
        try {
            return context.getResources().getIdentifier(
                    PATCHED_MARKER, "bool", context.getPackageName()) != 0;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean enabled() {
        try {
            return SmartLifeSettings.liquidGlassNavigation();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Called by GlassBackdropLayout (the tab content container) once it is attached. Finds the
     * sibling TabWidget and turns it into a floating glass capsule.
     */
    static void install(GlassBackdropLayout content) {
        content.post(() -> {
            try {
                installWhenReady(content);
            } catch (Throwable t) {
                Log.e(TAG, "Liquid glass install failed", t);
            }
        });
    }

    private static void installWhenReady(GlassBackdropLayout content) {
        // Installed once per content view: it is installed again on every attach, and the
        // background alone is no guard (INavBar.c() may have replaced it while detached).
        if (content.controller != null || !(content.getParent() instanceof ViewGroup)) return;
        ViewGroup host = (ViewGroup) content.getParent();
        View tabs = host.findViewById(android.R.id.tabs);
        if (!(tabs instanceof TabWidget)) {
            Log.w(TAG, "No TabWidget next to the tab content; glass not installed");
            return;
        }
        TabWidget navigation = (TabWidget) tabs;
        if (navigation.getBackground() instanceof GlassDrawable) return;  // Another content view.

        Backdrop backdrop = backdrop(content, navigation);
        GlassController controller = new GlassController(navigation, content, find(host, "tab_divider"), backdrop);
        content.controller = controller;
        for (ViewParent parent = navigation.getParent();
                parent instanceof ViewGroup;
                parent = parent.getParent()) {
            ((ViewGroup) parent).setClipChildren(false);
            ((ViewGroup) parent).setClipToPadding(false);
            if (parent == host) break;
        }
        controller.layout.apply();
        navigation.setBackground(controller.material);
        navigation.addOnAttachStateChangeListener(controller);
        if (navigation.isAttachedToWindow()) controller.attach();
        Log.i(TAG, backdrop == null ? "Installed glass material without refraction"
                : "Installed live AGSL glass");
    }

    static Backdrop backdrop(GlassBackdropLayout target, View surface) {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                RenderNode source = target.backdropNode();
                if (source == null) throw new IllegalStateException("Backdrop is not recorded");
                return new GlassBackdrop(source, target, surface);
            } catch (RuntimeException exception) {
                Log.w(TAG, "Refractive backdrop unavailable", exception);
            }
        }
        return null;
    }

    static View find(View root, String name) {
        int id = root.getResources().getIdentifier(name, "id", root.getContext().getPackageName());
        return id == 0 ? null : root.findViewById(id);
    }

    interface Backdrop {
        boolean draw(Canvas canvas, RectF bounds, float cornerRadius, boolean dark, float parallax,
                     float engagement, int opacity);
        void drawLens(Canvas canvas, RectF bounds, boolean dark, float press, ViewGroup menu,
                      int activeColor, Paint composite);
        void release();
    }
}
