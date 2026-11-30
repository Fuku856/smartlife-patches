package app.smartlife.extension.glass;

import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.TabWidget;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Turns the stacked tab bar into a floating capsule: the tab content is stretched to the bottom
 * of the screen so it can be seen (and refracted) through the glass, and the scrolling lists of
 * each tab get extra bottom padding so their last items can still be scrolled above the bar.
 *
 * Tabs whose page has no vertical scrolling view (web tabs, for example) get the padding on the
 * page root instead, so nothing ends up hidden under the bar.
 */
final class GlassLayout implements ViewTreeObserver.OnGlobalLayoutListener {
    private static final float SIDE_MARGIN_DP = 16f;
    private static final float BOTTOM_GAP_DP = 8f;
    private static final float PADDING_DP = 4f;
    private static final float EXTRA_HEIGHT_DP = 6f;
    private static final float MAX_ITEM_WIDTH_DP = 96f;

    private final TabWidget navigation;
    private final GlassBackdropLayout content;
    private final View divider;
    private final float density;
    private final int[] location = new int[2];
    private final int[] rootLocation = new int[2];
    /** Original bottom padding and clipToPadding of each padded view. */
    private final Map<View, Original> padded = new WeakHashMap<>();
    private ViewTreeObserver observer;
    private boolean applied;

    GlassLayout(TabWidget navigation, GlassBackdropLayout content, View divider) {
        this.navigation = navigation;
        this.content = content;
        this.divider = divider;
        density = navigation.getResources().getDisplayMetrics().density;
    }

    private int dp(float value) {
        return Math.round(value * density);
    }

    void apply() {
        if (applied) return;
        applied = true;
        if (content.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) content.getLayoutParams();
            if (params.bottomMargin != 0) {
                params.bottomMargin = 0;
                content.setLayoutParams(params);
            }
        }
        navigation.setStripEnabled(false);
        int padding = dp(PADDING_DP);
        navigation.setPadding(padding, padding, padding, padding);
        ViewGroup.LayoutParams params = navigation.getLayoutParams();
        if (params instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams frame = (FrameLayout.LayoutParams) params;
            frame.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            if (frame.height > 0) frame.height += dp(EXTRA_HEIGHT_DP);
            frame.bottomMargin = dp(BOTTOM_GAP_DP);
            navigation.setLayoutParams(frame);
        }
        hideDivider();
    }

    void attach() {
        if (observer != null) return;
        observer = content.getViewTreeObserver();
        observer.addOnGlobalLayoutListener(this);
    }

    void detach() {
        if (observer != null && observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
        observer = null;
    }

    private void hideDivider() {
        // INavBar.e() can recolor and resize the divider later, but never shows it again.
        if (divider != null && divider.getVisibility() != View.GONE) divider.setVisibility(View.GONE);
    }

    @Override public void onGlobalLayout() {
        hideDivider();
        if (!(navigation.getLayoutParams() instanceof FrameLayout.LayoutParams)
                || !(navigation.getParent() instanceof View)) return;
        View host = (View) navigation.getParent();
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) navigation.getLayoutParams();

        int tabs = 0;
        for (int i = 0; i < navigation.getChildCount(); i++) {
            if (navigation.getChildAt(i).getVisibility() != View.GONE) tabs++;
        }
        int width = Math.min(host.getWidth() - 2 * dp(SIDE_MARGIN_DP),
                Math.max(1, tabs) * dp(MAX_ITEM_WIDTH_DP) + 2 * dp(PADDING_DP));
        int bottom = dp(BOTTOM_GAP_DP) + navigationBarOverlap(host);
        boolean changed = false;
        if (width > 0 && params.width != width) {
            params.width = width;
            changed = true;
        }
        if (params.bottomMargin != bottom) {
            params.bottomMargin = bottom;
            changed = true;
        }
        if (changed) {
            navigation.setLayoutParams(params);
            return; // The next layout pass updates the content padding.
        }
        if (navigation.getHeight() > 0) {
            updatePadding(Math.max(0, content.getBottom() - navigation.getTop()));
        }
    }

    /**
     * How far the system navigation bar reaches into the host, when the app draws behind it.
     * Only the navigation bar is counted: the system window inset also holds the keyboard,
     * which would lift the capsule above an open keyboard.
     */
    @SuppressWarnings("deprecation")
    private int navigationBarOverlap(View host) {
        WindowInsets insets = host.getRootWindowInsets();
        if (insets == null) return 0;
        int inset = Build.VERSION.SDK_INT >= 30
                ? insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                : insets.getStableInsetBottom();
        if (inset <= 0) return 0;
        View root = host.getRootView();
        host.getLocationInWindow(location);
        root.getLocationInWindow(rootLocation);
        int below = (rootLocation[1] + root.getHeight()) - (location[1] + host.getHeight());
        return Math.max(0, inset - below);
    }

    private void updatePadding(int overlap) {
        for (int i = 0; i < content.getChildCount(); i++) {
            View page = content.getChildAt(i);
            if (page.getVisibility() != View.VISIBLE || page.getHeight() == 0) continue;
            if (isVerticalScroller(page)) {
                // The page root is the scroller itself: it takes the padding directly, and the
                // root fallback below must not reset it on the same view.
                if (reachesBar(page, 0)) setPadding(page, overlap, true);
                continue;
            }
            // The page may already carry the fallback padding, which lifts its scrollers off
            // the bottom; still count them as reaching the bar so the padding moves to them.
            Original pageOriginal = padded.get(page);
            int lifted = pageOriginal == null ? 0 : pageOriginal.extra;
            boolean found = padScrollers(page, overlap, lifted);
            // Pad the page itself only while it has no scrolling view that takes the padding.
            setPadding(page, found ? 0 : overlap, false);
        }
    }

    private boolean padScrollers(View view, int overlap, int lifted) {
        if (view.getVisibility() != View.VISIBLE) return false;
        if (isVerticalScroller(view)) {
            if (reachesBar(view, lifted)) {
                setPadding(view, overlap, true);
                return true;
            }
            return false;
        }
        if (!(view instanceof ViewGroup)) return false;
        ViewGroup group = (ViewGroup) view;
        boolean found = false;
        for (int i = 0; i < group.getChildCount(); i++) {
            found |= padScrollers(group.getChildAt(i), overlap, lifted);
        }
        return found;
    }

    /** A scroller whose bottom edge reaches the bottom of the tab content (behind the bar). */
    private boolean reachesBar(View view, int lifted) {
        if (view.getWidth() < content.getWidth() / 2) return false;
        view.getLocationInWindow(location);
        int bottom = location[1] + view.getHeight();
        content.getLocationInWindow(rootLocation);
        int contentBottom = rootLocation[1] + content.getHeight();
        return bottom >= contentBottom - lifted - dp(2f);
    }

    private void setPadding(View view, int extra, boolean clip) {
        Original original = padded.get(view);
        if (original == null) {
            if (extra == 0) return;
            original = new Original(view.getPaddingBottom(),
                    view instanceof ViewGroup && ((ViewGroup) view).getClipToPadding());
            padded.put(view, original);
        }
        // Set the clipping even when the padding is already right: a view first padded as a
        // page root (clip unchanged) can later turn out to be a scroller.
        if (clip && view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            boolean clipToPadding = extra == 0 && original.clipToPadding;
            if (group.getClipToPadding() != clipToPadding) group.setClipToPadding(clipToPadding);
        }
        int expected = original.bottom + original.extra;
        if (view.getPaddingBottom() != expected) {
            // The app set its own bottom padding since; keep it as the base.
            original.bottom = view.getPaddingBottom();
        } else if (original.extra == extra) {
            return;
        }
        original.extra = extra;
        view.setPadding(view.getPaddingLeft(), view.getPaddingTop(), view.getPaddingRight(),
                original.bottom + extra);
    }

    private static final String RECYCLER_VIEW = "androidx.recyclerview.widget.RecyclerView";
    private static Method layoutManagerGetter;
    private static Method canScrollVertically;

    private static boolean isVerticalScroller(View view) {
        if (view instanceof android.widget.ScrollView || view instanceof android.widget.AbsListView) {
            return true;
        }
        for (Class<?> type = view.getClass(); type != null && type != View.class; type = type.getSuperclass()) {
            String name = type.getName();
            if (name.equals("androidx.core.widget.NestedScrollView")) return true;
            if (name.equals(RECYCLER_VIEW)) return isVerticalRecycler(type, view);
            if (name.startsWith("android.")) return false;
        }
        return false;
    }

    /**
     * Whether a RecyclerView ({@code recyclerType} is the androidx class itself) lays out
     * vertically. Both methods are looked up once on the public androidx classes and called
     * virtually: looking them up on the manager's own class fails for the package-private
     * managers R8 leaves behind (anonymous LinearLayoutManager subclasses and the like).
     */
    private static boolean isVerticalRecycler(Class<?> recyclerType, View recycler) {
        try {
            Method getter = layoutManagerGetter;
            Method vertical = canScrollVertically;
            if (getter == null || vertical == null || getter.getDeclaringClass() != recyclerType) {
                getter = recyclerType.getMethod("getLayoutManager");
                vertical = Class.forName(RECYCLER_VIEW + "$LayoutManager", false,
                        recyclerType.getClassLoader()).getMethod("canScrollVertically");
                layoutManagerGetter = getter;
                canScrollVertically = vertical;
            }
            Object manager = getter.invoke(recycler);
            return manager != null && (Boolean) vertical.invoke(manager);
        } catch (Throwable t) {
            return false;
        }
    }

    private static final class Original {
        int bottom;
        final boolean clipToPadding;
        int extra;

        Original(int bottom, boolean clipToPadding) {
            this.bottom = bottom;
            this.clipToPadding = clipToPadding;
        }
    }
}
