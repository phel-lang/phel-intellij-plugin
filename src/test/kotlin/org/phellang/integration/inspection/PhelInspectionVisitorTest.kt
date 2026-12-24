package org.phellang.integration.inspection

import com.intellij.codeInsight.daemon.impl.InspectionVisitorOptimizer
import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.LocalInspectionEP
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElement
import org.phellang.integration.PhelIntegrationTestCase

class PhelInspectionVisitorTest : PhelIntegrationTestCase() {

    /** The IDE reads from the overridden methods of a visitor which elements to pass to it. */
    fun testNoInspectionAsksForEveryElement() {
        val file = myFixture.configureByText("visitors.phel", "(ns app.visitors)\n")
        val inspections = LocalInspectionEP.LOCAL_INSPECTION.extensionList.filter { it.language == "Phel" }
        assertNotEmpty(inspections)

        for (inspection in inspections) {
            val tool = inspection.instantiateTool() as LocalInspectionTool
            val visitor = tool.buildVisitor(ProblemsHolder(InspectionManager.getInstance(project), file, true), true)
            val wanted = InspectionVisitorOptimizer.getAcceptingPsiTypes(visitor)

            assertFalse("${inspection.shortName} asks for $wanted", PsiElement::class.java in wanted)
        }
    }
}
