package org.phellang.integration.inspection

import com.intellij.codeHighlighting.HighlightDisplayLevel
import com.intellij.codeInsight.daemon.HighlightDisplayKey
import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.profile.codeInspection.InspectionProjectProfileManager
import org.phellang.integration.PhelIntegrationTestCase

/** An inspection that loses its registration, or is off from the start, marks nothing for users. */
class PhelRegisteredInspectionsTest : PhelIntegrationTestCase() {

    private val marks = mapOf(
        "PhelArityMismatch" to ("(inc 1 2)" to "ERROR: Wrong number of args (2) passed to 'inc'. Expected: 1."),
        "PhelBackslashNamespace" to
            ("(println app\\other)" to "WARNING: Backslash namespace separator is deprecated since Phel 0.35; use '.' instead"),
        "PhelDeprecatedFunction" to
            ("(to-php-array [1])" to "WARNING: 'to-php-array' is deprecated since 0.51.0. Use 'to-array' instead"),
        "PhelInvalidForm" to ("(recur 1)" to "ERROR: [PHEL010] Cannot use 'recur' here: no loop or function is around it"),
        "PhelKeyFirstDestructuring" to
            ("(defn f [{:name n}] n)" to
                "WARNING: Key-first map destructuring pair {:name n} is deprecated since Phel 0.51; write it binding-first, as {n :name}"),
        "PhelReaderError" to ("(def a 08)" to "ERROR: [PHEL120] Invalid number: 08"),
        "PhelRemovedShortFn" to
            ("(map |(inc $) [1])" to "ERROR: '|(...)' short functions were removed in Phel 0.50; write #(...) with % placeholders"),
        "PhelShadowedLetBinding" to ("(let [x 1] (let [x 2] x))" to "WEAK WARNING: Binding 'x' shadows an outer binding."),
        "PhelSupersededForm" to ("(php/-> d (format \"Y\"))" to "ERROR: [PHEL012] 'php/->' was removed as source in Phel 0.52"),
        "PhelUnresolvedSymbol" to ("(println nope)" to "WARNING: Cannot resolve symbol 'nope'"),
        "PhelUnusedImport" to ("(ns app.main (:require phel.string))" to "WEAK WARNING: Unused import"),
        "PhelUnusedLetBinding" to ("(let [a 1] 2)" to "WARNING: Binding 'a' is never used."),
        "PhelUnusedParameter" to ("(defn f [x] 1)" to "WEAK WARNING: Parameter 'x' is never used."),
        "PhelUnusedPrivateDefinition" to ("(defn- f [] 1)" to "WEAK WARNING: Private definition 'f' is never used."),
    )

    fun testEveryInspectionIsRegisteredAndOn() {
        assertSameElements(registeredInspections.map { it.shortName }, marks.keys)
        assertEmpty(registeredInspections.filterNot { it.enabledByDefault }.map { it.shortName })
    }

    fun testEveryInspectionMarksItsSampleInTheEditor() {
        enableAll()

        for ((inspection, mark) in marks) {
            val (code, expected) = mark

            assertEquals(code, listOf(expected), marksIn(code, inspection).map { "${it.severity.name}: ${it.description}" })
        }
    }

    fun testTheSeverityFromTheSettings() {
        enableAll()
        val profile = InspectionProjectProfileManager.getInstance(project).currentProfile

        for ((inspection, mark) in marks) {
            for (level in listOf(HighlightDisplayLevel.ERROR, HighlightDisplayLevel.WEAK_WARNING)) {
                profile.setErrorLevel(HighlightDisplayKey.find(inspection)!!, level, project)

                assertEquals(inspection, listOf(level.severity), marksIn(mark.first, inspection).map { it.severity })
            }
        }
    }

    private fun enableAll() =
        myFixture.enableInspections(*registeredInspections.map { it.instantiateTool() as LocalInspectionTool }.toTypedArray())

    private fun marksIn(code: String, inspection: String): List<HighlightInfo> {
        myFixture.configureByText("sample.phel", code)

        return myFixture.doHighlighting().filter { it.inspectionToolId == inspection }
    }
}
