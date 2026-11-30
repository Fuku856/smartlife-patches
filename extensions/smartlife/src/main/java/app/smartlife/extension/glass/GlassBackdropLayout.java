package app.smartlife.extension.glass;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RecordingCanvas;
import android.graphics.RenderNode;
import android.os.Build;
import android.util.AttributeSet;
import android.widget.FrameLayout;

/**
 * Replaces the {@code @android:id/tabcontent} FrameLayout of the home tab layout
 * (appshell_activity_multi_page_ex.xml). The patch swaps the element name, so this class is
 * inflated by the app itself.
 *
 * When liquid glass is on (Android 13+, hardware accelerated), the children are recorded into
 * a RenderNode that the glass bar samples as its backdrop, the same way BlurView's BlurTarget
 * does. When it is off, this is a plain FrameLayout.
 */
@SuppressWarnings("unused")
public final class GlassBackdropLayout extends FrameLayout {
    private final boolean enabled;
    private final Recorder recorder;
    /** Set once by LiquidGlass.install, so a later re-attach does not install it again. */
    GlassController controller;

    public GlassBackdropLayout(Context context) {
        this(context, null);
    }

    public GlassBackdropLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public GlassBackdropLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        enabled = LiquidGlass.enabled();
        recorder = enabled && Build.VERSION.SDK_INT >= 33 ? new Recorder() : null;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (enabled) LiquidGlass.install(this);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (recorder != null && canvas.isHardwareAccelerated()) {
            recorder.draw(this, canvas);
        } else {
            super.dispatchDraw(canvas);
        }
    }

    void drawChildren(Canvas canvas) {
        super.dispatchDraw(canvas);
    }

    /** The recorded children, or null when recording is off (below Android 13 or disabled). */
    RenderNode backdropNode() {
        return recorder == null ? null : recorder.node;
    }

    /** Kept in its own class so the RenderNode API is only resolved on Android 13+. */
    private static final class Recorder {
        final RenderNode node = new RenderNode("SmartLife glass backdrop source");

        void draw(GlassBackdropLayout layout, Canvas canvas) {
            int width = layout.getWidth();
            int height = layout.getHeight();
            node.setPosition(0, 0, width, height);
            RecordingCanvas recording = node.beginRecording(width, height);
            try {
                layout.drawChildren(recording);
            } finally {
                node.endRecording();
            }
            canvas.drawRenderNode(node);
        }
    }
}
