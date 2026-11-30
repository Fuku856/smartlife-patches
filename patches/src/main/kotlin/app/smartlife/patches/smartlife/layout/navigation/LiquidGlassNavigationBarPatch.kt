package app.smartlife.patches.smartlife.layout.navigation

import app.morphe.patcher.patch.resourcePatch
import app.smartlife.patches.smartlife.misc.fix.signature.spoofSignaturePatch
import app.smartlife.patches.smartlife.shared.Constants.COMPATIBILITY_SMARTLIFE
import app.smartlife.patches.smartlife.shared.logInfo
import app.smartlife.patches.smartlife.shared.logWarning
import org.w3c.dom.Element

/** The home tab layout: ThingFragmentTabHost > FrameLayout > [tabcontent, divider, TabWidget]. */
private const val TAB_LAYOUT = "res/layout/appshell_activity_multi_page_ex.xml"
private const val TAB_CONTENT_ID = "@android:id/tabcontent"
private const val BACKDROP_LAYOUT = "app.smartlife.extension.glass.GlassBackdropLayout"

@Suppress("unused")
val liquidGlassNavigationBarPatch = resourcePatch(
    name = "Liquid glass navigation bar",
    description = "Turns the bottom navigation bar into a floating glass capsule with an animated " +
        "selection lens that you can drag between tabs. The screen behind it is refracted on " +
        "Android 13 and newer; older versions get a translucent capsule. It can be switched off " +
        "in the in-app \"SmartLife Patches\" settings screen.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SMARTLIFE)

    // Provides the extension (GlassBackdropLayout and the settings) and the app context.
    dependsOn(spoofSignaturePatch)

    execute {
        if (!get(TAB_LAYOUT).exists()) {
            logWarning("Liquid glass navigation bar: $TAB_LAYOUT not found (app version may differ); skipped")
            return@execute
        }
        var replaced = false
        document(TAB_LAYOUT).use { document ->
            val elements = document.getElementsByTagName("*")
            for (index in 0 until elements.length) {
                val element = elements.item(index) as? Element ?: continue
                if (element.getAttribute("android:id") != TAB_CONTENT_ID) continue
                if (element.tagName != "FrameLayout") {
                    logWarning("Liquid glass navigation bar: tab content is a ${element.tagName}, not a FrameLayout; skipped")
                    return@use
                }
                // The app keeps finding it by @android:id/tabcontent, and the replacement is a
                // FrameLayout, so TabHost.setup() and the fragment transactions are unchanged.
                document.renameNode(element, element.namespaceURI, BACKDROP_LAYOUT)
                replaced = true
                break
            }
        }
        if (replaced) {
            logInfo("Liquid glass navigation bar: tab content in $TAB_LAYOUT replaced with $BACKDROP_LAYOUT")
        } else {
            logWarning("Liquid glass navigation bar: no $TAB_CONTENT_ID in $TAB_LAYOUT; skipped")
        }
    }
}
