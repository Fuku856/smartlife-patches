package app.smartlife.patches.smartlife.layout.navigation

import app.morphe.patcher.Fingerprint

/**
 * The app shell's navigation-bar builder (`np2.a(FragmentActivity)` in 7.12.6; R8 renames it).
 *
 * It walks its `List<TabConfig>` field (the tabs from `tab_config.json`, or the whole-house /
 * EAA / spatial tab sets), asks each ITabGetter for its fragment and tab view, and renumbers
 * `TabConfig.index` to the tab's position. Every way the home activity builds its tabs goes
 * through it, so filtering that list here removes a tab everywhere.
 *
 * Matched by its two log/exception strings and its single parameter (the activity, whose
 * androidx class name is obfuscated too).
 */
internal object TabListBuilderFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf("invalid tab config", "no tab for single config"),
    custom = { method, _ -> method.parameterTypes.size == 1 },
)
