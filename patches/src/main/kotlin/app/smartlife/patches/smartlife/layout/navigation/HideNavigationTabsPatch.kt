package app.smartlife.patches.smartlife.layout.navigation

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.smartlife.patches.smartlife.misc.fix.signature.spoofSignaturePatch
import app.smartlife.patches.smartlife.shared.Constants.COMPATIBILITY_SMARTLIFE
import app.smartlife.patches.smartlife.shared.localRegisterCount
import app.smartlife.patches.smartlife.shared.logInfo
import app.smartlife.patches.smartlife.shared.signature
import app.smartlife.patches.smartlife.shared.uniqueMatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

private const val EXTENSION_CLASS = "Lapp/smartlife/extension/SmartLifeSettings;"

@Suppress("unused")
val hideNavigationTabsPatch = bytecodePatch(
    name = "Hide navigation tabs",
    description = "Lets you remove the Explore, Smart and Mall tabs from the bottom navigation bar. " +
        "Each tab is a runtime toggle in the in-app \"SmartLife Patches\" settings screen. " +
        "Home and Profile always stay. All tabs are shown by default.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SMARTLIFE)

    // Provides the extension and the captured app context.
    dependsOn(spoofSignaturePatch)

    execute {
        val method = uniqueMatch(TabListBuilderFingerprint, "Navigation tab builder").method
        val thisRegister = localRegisterCount(method)

        // The tab list field is the List the builder reads from `this`; its name is obfuscated,
        // so take it from the code instead of hard-coding it.
        val tabListField = method.implementation!!.instructions
            .filter { it.opcode == Opcode.IGET_OBJECT }
            .firstOrNull {
                (it as TwoRegisterInstruction).registerB == thisRegister &&
                    ((it as ReferenceInstruction).reference as FieldReference).let { field ->
                        field.definingClass == method.definingClass && field.type == "Ljava/util/List;"
                    }
            }
            ?.let { (it as ReferenceInstruction).reference as FieldReference }
            ?: throw PatchException("Hide navigation tabs: no List field read in ${method.signature}")

        if (localRegisterCount(method) < 1) {
            throw PatchException("Hide navigation tabs: no free register in ${method.signature}")
        }

        val field = "${tabListField.definingClass}->${tabListField.name}:${tabListField.type}"
        // At index 0 every local register is free; p0 is `this`.
        method.addInstructions(
            0,
            """
                iget-object v0, p0, $field
                invoke-static { v0 }, $EXTENSION_CLASS->filterNavigationTabs(Ljava/util/List;)Ljava/util/List;
                move-result-object v0
                iput-object v0, p0, $field
            """,
        )
        logInfo("Navigation tab builder hooked: ${method.signature} (field $field)")
    }
}
