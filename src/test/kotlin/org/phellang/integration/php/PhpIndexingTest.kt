package org.phellang.integration.php

import com.intellij.openapi.project.IndexNotReadyException
import com.intellij.testFramework.DumbModeTestUtils
import org.phellang.language.psi.references.PhpIndexBridge

class PhpIndexingTest : PhpClassTestCase() {

    /** The IDE asks again after the exception. "No such class" would stay as the answer. */
    fun testAClassDuringIndexing() {
        DumbModeTestUtils.computeInDumbModeSynchronously(project) {
            assertThrows(IndexNotReadyException::class.java) { PhpIndexBridge.findClassesByFqn(project, "\\App\\Foo") }
        }
    }
}
