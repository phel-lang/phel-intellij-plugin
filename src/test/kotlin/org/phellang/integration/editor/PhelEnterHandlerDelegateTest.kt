package org.phellang.integration.editor

import com.intellij.codeInsight.editorActions.enter.EnterHandlerDelegate
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.actionSystem.EditorActionHandler
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiFile
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.junit.jupiter.MockitoExtension
import org.phellang.editor.enter.PhelEnterHandlerDelegate

@ExtendWith(MockitoExtension::class)
class PhelEnterHandlerDelegateTest {

    @Mock
    private lateinit var mockPsiFile: PsiFile

    @Mock
    private lateinit var mockEditor: Editor

    @Mock
    private lateinit var mockDataContext: DataContext

    @Mock
    private lateinit var mockOriginalHandler: EditorActionHandler

    private lateinit var enterHandlerDelegate: PhelEnterHandlerDelegate

    @BeforeEach
    fun setUp() {
        enterHandlerDelegate = PhelEnterHandlerDelegate()
    }

    @Test
    fun `should continue for non-Phel files`() {
        `when`(mockPsiFile.fileType).thenReturn(mock())

        val result = enterHandlerDelegate.preprocessEnter(
            mockPsiFile, mockEditor, Ref(10), Ref(0), mockDataContext, mockOriginalHandler
        )

        assertEquals(EnterHandlerDelegate.Result.Continue, result)
    }

    @Test
    fun `postProcessEnter should always return Continue`() {
        val result = enterHandlerDelegate.postProcessEnter(mockPsiFile, mockEditor, mockDataContext)

        assertEquals(EnterHandlerDelegate.Result.Continue, result)
    }
}
