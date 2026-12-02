package app.smartlife.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A self-contained "SmartLife Patches" settings screen, built programmatically so it needs no
 * bundled resources. Shown from the two injected entry points (long-press the settings button in
 * the profile tab, and long-press the toolbar of the in-app Settings screen).
 */
@SuppressWarnings("unused")
public final class SmartLifeSettingsScreen {

    private interface BooleanCallback {
        void onChanged(boolean value);
    }

    private SmartLifeSettingsScreen() {}

    private static boolean isJapanese() {
        return "ja".equals(Locale.getDefault().getLanguage());
    }

    private static String text(String ja, String en) {
        return isJapanese() ? ja : en;
    }

    /**
     * Attach a long-press handler to a view (the profile-tab settings button, or the Settings
     * screen toolbar) that opens the SmartLife Patches screen. Called from patched app code.
     */
    public static void attachSettingsLongPress(final View view) {
        if (view == null) return;
        try {
            view.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    show(v.getContext());
                    return true;
                }
            });
        } catch (Throwable ignored) {
        }
    }

    /** Entry point called from patched app code with an Activity context. */
    public static void show(Context context) {
        if (context == null) return;
        try {
            // Fallback in case the early capture did not run.
            SmartLifeSettings.init(context);

            int pad = dp(context, 20);
            final ChangeTracker tracker = new ChangeTracker();

            ScrollView scroll = new ScrollView(context);
            LinearLayout root = new LinearLayout(context);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(pad, pad, pad, pad);
            scroll.addView(root);

            boolean hasAnySection = false;

            List<View> aiRows = new ArrayList<>();
            boolean hideAiApplied = SmartLifeSettings.isPatchApplied(SmartLifeSettings.PATCH_HIDE_AI);
            // The app shows the Plus badge only with the AI assistant, so its row is greyed out
            // while the AI assistant is hidden.
            final List<View> plusRows = new ArrayList<>();
            if (hideAiApplied) {
                aiRows.add(toggleRow(context, tracker,
                        text("AIアシスタントを非表示", "Hide AI assistant"),
                        text("Hey Tuya の AI バー・AI タブ・フローティングボール・ショートカットを隠します。",
                                "Hide the Hey Tuya AI bar, AI tab, floating ball and shortcut."),
                        SmartLifeSettings.KEY_HIDE_AI, true,
                        hidden -> setRowsEnabled(plusRows, !hidden)));
            }
            if (SmartLifeSettings.isPatchApplied(SmartLifeSettings.PATCH_HIDE_AI_PLUS_BADGE)) {
                plusRows.add(toggleRow(context, tracker,
                        text("AI Plus バッジを非表示", "Hide AI Plus badge"),
                        text("ホーム右上の「+」ボタン横の「Plus」(AI サブスクの体験版案内) を隠します。"
                                        + "AI アシスタントを非表示にしている間は常に隠れます。",
                                "Hide the \"Plus\" badge (AI subscription trial) next to the home "
                                        + "\"+\" button. Always hidden while the AI assistant is hidden."),
                        SmartLifeSettings.KEY_HIDE_AI_PLUS_BADGE, true, null));
                if (hideAiApplied) {
                    setRowsEnabled(plusRows,
                            !SmartLifeSettings.getBoolean(SmartLifeSettings.KEY_HIDE_AI, true));
                }
                aiRows.addAll(plusRows);
            }
            hasAnySection |= addSection(root, context, text("AI", "AI"), aiRows, hasAnySection);

            List<View> homeRows = new ArrayList<>();
            if (SmartLifeSettings.isPatchApplied(SmartLifeSettings.PATCH_HIDE_HOME_RECOMMENDATIONS)) {
                homeRows.add(toggleRow(context, tracker,
                        text("ホームのおすすめを非表示", "Hide home recommendations"),
                        text("ホーム画面の「おすすめ」カードを表示しません。",
                                "Hide the \"Recommended\" cards on the home screen."),
                        SmartLifeSettings.KEY_HIDE_HOME_RECOMMENDATIONS, true, null));
            }
            hasAnySection |= addSection(root, context, text("ホーム", "Home"), homeRows, hasAnySection);

            List<View> smartRows = new ArrayList<>();
            if (SmartLifeSettings.isPatchApplied(SmartLifeSettings.PATCH_HIDE_SMART_APP_TAB)) {
                smartRows.add(toggleRow(context, tracker,
                        text("Smart App タブを非表示", "Hide Smart App tab"),
                        text("スマートタブ上部の「Smart App」タブ (AI アプリ作成) を表示しません。",
                                "Hide the \"Smart App\" (AI app builder) tab on the smart tab."),
                        SmartLifeSettings.KEY_HIDE_SMART_APP_TAB, true, null));
            }
            if (SmartLifeSettings.isPatchApplied(SmartLifeSettings.PATCH_HIDE_SCENE_RECOMMENDATIONS)) {
                smartRows.add(toggleRow(context, tracker,
                        text("シーンのおすすめを非表示", "Hide scene recommendations"),
                        text("自動化・ワンクリック実行の一覧の下に出る「おすすめ」を表示しません。",
                                "Hide the recommended scenes under the automation and tap-to-run lists."),
                        SmartLifeSettings.KEY_HIDE_SCENE_RECOMMENDATIONS, true, null));
            }
            hasAnySection |= addSection(root, context, text("スマート", "Smart"), smartRows, hasAnySection);

            List<View> navRows = new ArrayList<>();
            if (SmartLifeSettings.isPatchApplied(SmartLifeSettings.PATCH_LIQUID_GLASS)) {
                final List<View> glassChildren = new ArrayList<>();
                navRows.add(toggleRow(context, tracker,
                        text("Liquid Glass", "Liquid glass"),
                        text("下部バーを、背後の画面を屈折させる浮いたガラスのカプセルにします"
                                        + "（屈折は Android 13 以降）。",
                                "Show the bottom bar as a floating glass capsule that refracts the "
                                        + "screen behind it (refraction needs Android 13 or newer)."),
                        SmartLifeSettings.KEY_LIQUID_GLASS_NAV, true,
                        enabled -> setRowsEnabled(glassChildren, enabled)));

                glassChildren.add(toggleRow(context, tracker,
                        text("屈折エフェクト", "Refraction"),
                        text("背後の画面をガラス越しに屈折させます（Android 13 以降）。"
                                        + "オフにすると半透明のガラスになり、動作が軽くなります。",
                                "Refract the screen behind the glass (Android 13 or newer). Off "
                                        + "uses a translucent glass, which is lighter."),
                        SmartLifeSettings.KEY_LIQUID_GLASS_REFRACTION, true, null));
                glassChildren.add(toggleRow(context, tracker,
                        text("タブのラベルを表示", "Show tab labels"),
                        text("オフにするとアイコンだけになります。",
                                "Turn off to show only the icons."),
                        SmartLifeSettings.KEY_LIQUID_GLASS_LABELS, true, null));
                glassChildren.add(sliderRow(context, tracker,
                        text("バーの下の余白", "Bar bottom gap"),
                        SmartLifeSettings.KEY_LIQUID_GLASS_BOTTOM,
                        SmartLifeSettings.LIQUID_GLASS_BOTTOM_RANGE, "dp"));
                glassChildren.add(sliderRow(context, tracker,
                        text("バーの左右の余白", "Bar side gap"),
                        SmartLifeSettings.KEY_LIQUID_GLASS_SIDE,
                        SmartLifeSettings.LIQUID_GLASS_SIDE_RANGE, "dp"));

                boolean glassEnabled = SmartLifeSettings.getBoolean(
                        SmartLifeSettings.KEY_LIQUID_GLASS_NAV, true);
                setRowsEnabled(glassChildren, glassEnabled);
                navRows.addAll(glassChildren);
            }

            if (SmartLifeSettings.isPatchApplied(SmartLifeSettings.PATCH_HIDE_NAVIGATION_TABS)) {
                navRows.add(toggleRow(context, tracker,
                        text("Explore（発見）タブを非表示", "Hide Explore tab"),
                        text("下部バーから Explore（発見）タブを取り除きます。",
                                "Remove the Explore tab from the bottom bar."),
                        SmartLifeSettings.KEY_HIDE_NAV_EXPLORE, false, null));
                navRows.add(toggleRow(context, tracker,
                        text("スマートタブを非表示", "Hide Smart tab"),
                        text("下部バーからスマートタブを取り除きます。シーン・自動化の画面に入れなくなります。",
                                "Remove the Smart tab from the bottom bar. Scenes and automations "
                                        + "can no longer be opened."),
                        SmartLifeSettings.KEY_HIDE_NAV_SMART, false, null));
                navRows.add(toggleRow(context, tracker,
                        text("Mall タブを非表示", "Hide Mall tab"),
                        text("下部バーから Mall（ショップ）タブを取り除きます（表示される地域のみ）。",
                                "Remove the Mall (shop) tab from the bottom bar, where it is shown."),
                        SmartLifeSettings.KEY_HIDE_NAV_MALL, false, null));
            }
            hasAnySection |= addSection(root, context,
                    text("ナビゲーションバー", "Navigation bar"), navRows, hasAnySection);

            if (!hasAnySection) {
                TextView empty = new TextView(context);
                empty.setText(text(
                        "アプリ内で切り替えられるパッチは適用されていません。",
                        "No runtime-configurable patches are applied."));
                empty.setTextSize(14);
                empty.setAlpha(0.7f);
                root.addView(empty);
            }

            TextView note = new TextView(context);
            note.setText(text(
                    "変更はアプリの再起動後に反映されます。閉じるときに再起動するか確認します。"
                            + "広告とテレメトリはパッチ適用時に除去済みのため、ここでは切り替えません。",
                    "Changes take effect after the app restarts; you are asked to restart when "
                            + "closing this screen. Ads and telemetry are removed at patch time "
                            + "and are not toggled here."));
            note.setPadding(0, dp(context, 16), 0, 0);
            note.setAlpha(0.6f);
            root.addView(note);

            addAboutSection(context, root);

            // Every value is committed as soon as it changes, so "Save" only closes the screen.
            new AlertDialog.Builder(context)
                    .setTitle("SmartLife Patches")
                    .setView(scroll)
                    .setPositiveButton(text("保存", "Save"), null)
                    .setOnDismissListener(d -> {
                        if (tracker.changed()) showRestartDialog(context);
                    })
                    .show();
        } catch (Throwable ignored) {
        }
    }

    /** Adds a section header and its rows only when {@code rows} is non-empty. */
    private static boolean addSection(LinearLayout root, Context context, String title,
                                      List<View> rows, boolean hasPreviousSection) {
        if (rows.isEmpty()) return false;
        if (hasPreviousSection) root.addView(divider(context));

        TextView header = new TextView(context);
        header.setText(title);
        header.setTextSize(14);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        // Category titles in the accent color, as in Android preference screens; without a
        // usable accent, the dimmed text color used before.
        Integer accent = accentColor(context);
        if (accent != null) {
            header.setTextColor(accent);
        } else {
            header.setAlpha(0.7f);
        }
        header.setPadding(0, hasPreviousSection ? dp(context, 14) : 0, 0, dp(context, 2));
        root.addView(header);
        for (View row : rows) {
            root.addView(row);
        }
        return true;
    }

    /** Version and repository link, at the bottom of the screen. Values come from Gradle. */
    private static void addAboutSection(Context context, LinearLayout root) {
        List<View> aboutRows = new ArrayList<>();
        aboutRows.add(infoRow(context, "SmartLife Patches",
                "v" + BuildConfig.PATCHES_VERSION + "  ·  by " + BuildConfig.PATCHES_AUTHOR
                        + "  ·  " + BuildConfig.PATCHES_LICENSE, null, false));
        aboutRows.add(infoRow(context, "GitHub", BuildConfig.PATCHES_REPOSITORY,
                "https://github.com/" + BuildConfig.PATCHES_REPOSITORY, true));
        addSection(root, context, text("このパッチについて", "About"), aboutRows, true);
    }

    /**
     * A row with a title and a summary. With a {@code url} it opens that link when tapped;
     * {@code gitHubIcon} shows the GitHub mark in front of the texts.
     */
    private static View infoRow(final Context context, String title, String summary,
                                final String url, boolean gitHubIcon) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(context, 10), 0, dp(context, 10));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView t = new TextView(context);
        t.setText(title);
        t.setTextSize(16);
        texts.addView(t);

        TextView s = new TextView(context);
        s.setText(summary);
        s.setTextSize(12);
        s.setAlpha(0.6f);
        texts.addView(s);

        if (gitHubIcon) {
            int size = dp(context, 24);
            ImageView image = new ImageView(context);
            // Follow the text color so the mark stays visible in dark mode.
            image.setImageDrawable(new GitHubIcon(t.getCurrentTextColor(), size));
            // Decorative: the row's texts already say "GitHub" to screen readers.
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.rightMargin = dp(context, 14);
            row.addView(image, params);
        }
        row.addView(texts);

        if (url != null) {
            TypedValue ripple = new TypedValue();
            if (context.getTheme().resolveAttribute(
                    android.R.attr.selectableItemBackground, ripple, true)) {
                row.setBackgroundResource(ripple.resourceId);
            }
            row.setOnClickListener(v -> openUrl(context, url));
        }
        return row;
    }

    private static void openUrl(Context context, String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            // The view's context is often a ContextThemeWrapper around the Activity; start from
            // the Activity so the browser opens on top of the app instead of as a new task.
            Activity activity = findActivity(context);
            if (activity != null) {
                activity.startActivity(intent);
            } else {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
            }
        } catch (Throwable e) {
            Toast.makeText(context, text("リンクを開けませんでした", "Could not open the link"),
                    Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * The theme's accent color, or null when the theme has none or it would not be readable.
     * The attribute can hold a color or a reference to a color state list; reading
     * {@link TypedValue#data} of the latter gives a resource index, not a color.
     */
    private static Integer accentColor(Context context) {
        try {
            TypedValue value = new TypedValue();
            if (!context.getTheme().resolveAttribute(android.R.attr.colorAccent, value, true)) {
                return null;
            }
            int color;
            if (value.type >= TypedValue.TYPE_FIRST_COLOR_INT
                    && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
                color = value.data;
            } else if (value.resourceId != 0) {
                color = context.getColorStateList(value.resourceId).getDefaultColor();
            } else {
                return null;
            }
            // The background is the opposite of the text color: dark text means a light
            // background. Skip an accent that would nearly vanish on it.
            boolean lightBackground = luminance(new TextView(context).getCurrentTextColor()) < 0.5f;
            float accentLuminance = luminance(color);
            if (Color.alpha(color) < 0x80
                    || (lightBackground ? accentLuminance > 0.85f : accentLuminance < 0.15f)) {
                return null;
            }
            return color;
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static float luminance(int color) {
        return (0.299f * Color.red(color) + 0.587f * Color.green(color)
                + 0.114f * Color.blue(color)) / 255f;
    }

    /** A thin line between categories, in a faint shade of the text color (works in dark mode). */
    private static View divider(Context context) {
        View line = new View(context);
        int textColor = new TextView(context).getCurrentTextColor();
        line.setBackgroundColor((textColor & 0x00FFFFFF) | 0x1F000000);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(context, 1)));
        params.topMargin = dp(context, 10);
        line.setLayoutParams(params);
        return line;
    }

    private static void setRowsEnabled(List<View> rows, boolean enabled) {
        for (View row : rows) {
            setViewTreeEnabled(row, enabled);
            row.setAlpha(enabled ? 1f : 0.4f);
        }
    }

    private static void setViewTreeEnabled(View view, boolean enabled) {
        view.setEnabled(enabled);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                setViewTreeEnabled(group.getChildAt(i), enabled);
            }
        }
    }

    private static View toggleRow(final Context context, final ChangeTracker tracker,
                                  String title, String summary,
                                  final String key, boolean defaultValue,
                                  final BooleanCallback onToggled) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(context, 10), 0, dp(context, 10));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView t = new TextView(context);
        t.setText(title);
        t.setTextSize(16);
        texts.addView(t);

        TextView s = new TextView(context);
        s.setText(summary);
        s.setTextSize(12);
        s.setAlpha(0.6f);
        texts.addView(s);

        final Switch sw = new Switch(context);
        boolean initial = SmartLifeSettings.getBoolean(key, defaultValue);
        sw.setChecked(initial);
        tracker.track(key, initial);
        final boolean[] reverting = {false};
        sw.setOnCheckedChangeListener((button, isChecked) -> {
            if (reverting[0]) return;
            if (!SmartLifeSettings.setBoolean(key, isChecked)) {
                // Never silently drop a change: tell the user and revert the switch.
                Toast.makeText(context, text("設定を保存できませんでした",
                        "Could not save the setting"), Toast.LENGTH_SHORT).show();
                reverting[0] = true;
                button.setChecked(!isChecked);
                reverting[0] = false;
                return;
            }
            tracker.update(key, isChecked);
            if (onToggled != null) onToggled.onChanged(isChecked);
        });

        TypedValue ripple = new TypedValue();
        if (context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)) {
            row.setBackgroundResource(ripple.resourceId);
        }
        row.setOnClickListener(v -> {
            if (v.isEnabled() && sw.isEnabled()) sw.toggle();
        });

        row.addView(texts);
        row.addView(sw);
        return row;
    }

    /**
     * A setting row that shows its current value and opens a slider dialog when tapped, in the
     * style of Morphe's SeekBarPreference: the value above the slider, the range at its ends,
     * and OK / Cancel / Reset buttons. {@code range} is {min, max, step, default}.
     */
    private static View sliderRow(final Context context, final ChangeTracker tracker,
                                  final String title, final String key,
                                  final int[] range, final String unit) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(context, 10), 0, dp(context, 10));

        TextView t = new TextView(context);
        t.setText(title);
        t.setTextSize(16);
        row.addView(t);

        final TextView value = new TextView(context);
        value.setTextSize(12);
        value.setAlpha(0.6f);
        int initial = SmartLifeSettings.rangedInt(key, range);
        tracker.track(key, initial);
        value.setText(initial + unit);
        row.addView(value);

        TypedValue ripple = new TypedValue();
        if (context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)) {
            row.setBackgroundResource(ripple.resourceId);
        }
        row.setOnClickListener(v -> {
            if (v.isEnabled()) showSliderDialog(context, tracker, title, key, range, unit, value);
        });
        return row;
    }

    private static void showSliderDialog(final Context context, final ChangeTracker tracker,
                                         String title, final String key, final int[] range,
                                         final String unit, final TextView summary) {
        final int min = range[0];
        final int step = range[2];
        final int[] pending = {SmartLifeSettings.rangedInt(key, range)};

        Integer accent = accentColor(context);

        final TextView current = new TextView(context);
        current.setGravity(Gravity.CENTER);
        current.setTextSize(16);
        if (accent != null) current.setTextColor(accent);
        current.setText(pending[0] + unit);

        final SeekBar seekBar = new SeekBar(context);
        seekBar.setMax((range[1] - min) / step);
        seekBar.setProgress((pending[0] - min) / step);
        if (accent != null) {
            seekBar.setProgressTintList(ColorStateList.valueOf(accent));
            seekBar.setThumbTintList(ColorStateList.valueOf(accent));
        }
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                pending[0] = min + progress * step;
                current.setText(pending[0] + unit);
            }

            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });

        LinearLayout center = new LinearLayout(context);
        center.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = dp(context, 8);
        labelParams.bottomMargin = dp(context, 8);
        center.addView(current, labelParams);
        center.addView(seekBar, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);

        LinearLayout seekRow = new LinearLayout(context);
        seekRow.setOrientation(LinearLayout.HORIZONTAL);
        seekRow.setGravity(Gravity.BOTTOM);
        seekRow.setPadding(dp(context, 20), dp(context, 8), dp(context, 20), dp(context, 8));
        TextView minLabel = new TextView(context);
        minLabel.setText(range[0] + unit);
        seekRow.addView(minLabel);
        LinearLayout.LayoutParams centerParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        centerParams.leftMargin = dp(context, 8);
        centerParams.rightMargin = dp(context, 8);
        seekRow.addView(center, centerParams);
        TextView maxLabel = new TextView(context);
        maxLabel.setText(range[1] + unit);
        seekRow.addView(maxLabel);

        final AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(title)
                .setView(seekRow)
                .setPositiveButton(android.R.string.ok, (d, which) -> {
                    if (pending[0] == SmartLifeSettings.rangedInt(key, range)) return;
                    if (SmartLifeSettings.setInt(key, pending[0])) {
                        tracker.update(key, pending[0]);
                        summary.setText(pending[0] + unit);
                    } else {
                        Toast.makeText(context, text("設定を保存できませんでした",
                                "Could not save the setting"), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(text("リセット", "Reset"), null)
                .create();
        dialog.show();
        // Reset only moves the slider back to the default; OK still saves it, as in Morphe.
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            pending[0] = range[3];
            seekBar.setProgress((range[3] - min) / step);
            current.setText(range[3] + unit);
        });
    }

    /**
     * The values shown when the screen opened and the values saved since, so closing it asks
     * for a restart only when something really changed (switching a toggle back does not count).
     */
    private static final class ChangeTracker {
        private final Map<String, Object> initial = new HashMap<>();
        private final Map<String, Object> current = new HashMap<>();

        void track(String key, Object value) {
            initial.put(key, value);
            current.put(key, value);
        }

        void update(String key, Object value) {
            current.put(key, value);
        }

        boolean changed() {
            return !initial.equals(current);
        }
    }

    /** Every setting is read once per process, so a change needs an app restart to apply. */
    private static void showRestartDialog(final Context context) {
        try {
            Activity activity = findActivity(context);
            if (activity != null && (activity.isFinishing() || activity.isDestroyed())) return;
            new AlertDialog.Builder(context)
                    .setTitle(text("再起動が必要です", "Restart required"))
                    .setMessage(text("変更を反映するにはアプリを再起動してください。",
                            "Restart the app to apply the changes."))
                    .setPositiveButton(text("再起動", "Restart"), (d, which) -> restartApp(context))
                    .setNegativeButton(text("後で", "Later"), null)
                    .show();
        } catch (Throwable ignored) {
        }
    }

    private static Activity findActivity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) return (Activity) context;
            Context base = ((ContextWrapper) context).getBaseContext();
            if (base == context) return null;
            context = base;
        }
        return null;
    }

    /**
     * Relaunches the app from its launcher activity in a new task and ends this process, as
     * Morphe's Utils.restartApp does. The settings are already committed to disk.
     */
    private static void restartApp(Context context) {
        try {
            String packageName = context.getPackageName();
            Intent launch = context.getPackageManager().getLaunchIntentForPackage(packageName);
            if (launch == null || launch.getComponent() == null) {
                throw new IllegalStateException("No launch intent");
            }
            Intent restart = Intent.makeRestartActivityTask(launch.getComponent());
            // Android 14 and later require an explicit package on this intent.
            restart.setPackage(packageName);
            context.startActivity(restart);
            System.exit(0);
        } catch (Throwable t) {
            Log.w(SmartLifeSettings.LOG_TAG, "Failed to restart app", t);
            try {
                Toast.makeText(context, text("アプリを手動で再起動してください",
                        "Please restart the app manually"), Toast.LENGTH_LONG).show();
            } catch (Throwable ignored) {
            }
        }
    }

    private static int dp(Context context, int value) {
        float density = context.getResources().getDisplayMetrics().density;
        return (int) (value * density + 0.5f);
    }
}
