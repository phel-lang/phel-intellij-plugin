package org.phellang.integration.editor

import com.intellij.ide.IdeEventQueue
import com.intellij.openapi.actionSystem.KeyboardShortcut
import com.intellij.openapi.keymap.Keymap
import com.intellij.openapi.keymap.KeymapManager
import com.intellij.openapi.keymap.ex.KeymapManagerEx
import com.intellij.openapi.util.Disposer
import org.phellang.integration.PhelIntegrationTestCase
import java.awt.event.KeyEvent
import javax.swing.KeyStroke

/** Ctrl+Alt+Shift+P and a second key, pressed for real. */
class PhelPareditShortcutsTest : PhelIntegrationTestCase() {

    private lateinit var keymap: Keymap

    override fun setUp() {
        super.setUp()

        val keymaps = KeymapManagerEx.getInstanceEx()
        val before = keymaps.activeKeymap
        keymap = keymaps.getKeymap(KeymapManager.DEFAULT_IDEA_KEYMAP)!!.deriveKeymap("Phel test")
        keymaps.activeKeymap = keymap
        Disposer.register(testRootDisposable) { keymaps.activeKeymap = before }
    }

    fun testEveryShortcut() {
        assertKeys("S", "(x (a<caret>) b)", "(x (a b))")
        assertKeys("B", "(a<caret> b)", "(a) b")
        assertKeys("shift S", "(a (b<caret>))", "((a b))")
        assertKeys("shift B", "(a b<caret>)", "a (b)")
        assertKeys("W", "(a <caret>b)", "(a (b))")
        assertKeys("V", "(a <caret>b)", "(a [b])")
        assertKeys("M", "(a <caret>b)", "(a {b})")
        assertKeys("U", "(a (b<caret> c))", "(a b c)")
        assertKeys("R", "(a (<caret>b c))", "(a b)")
    }

    /** As "Reformat with Prettier" does, which is on in every file of a project with Prettier, and first in PhpStorm. */
    fun testAnActionOfTheIdeWithTheSameFirstKeys() {
        keymap.addShortcut("EditorDuplicate", KeyboardShortcut(FIRST_KEYS, null))

        assertKeys("S", "(x (a<caret>) b)", "(x (a b))")

        myFixture.configureByText("a.txt", "a<caret>")
        press(FIRST_KEYS)
        assertEquals("The action of the IDE keeps the keys in other files", "a\na", myFixture.editor.document.text)
    }

    private fun assertKeys(second: String, before: String, after: String) {
        myFixture.configureByText("a.phel", before)
        press(FIRST_KEYS)
        press(KeyStroke.getKeyStroke(second))

        assertEquals("$second in $before", after, myFixture.editor.document.text)
    }

    private fun press(keys: KeyStroke) {
        for (event in listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED)) {
            IdeEventQueue.getInstance().keyEventDispatcher.dispatchKeyEvent(
                KeyEvent(
                    myFixture.editor.contentComponent, event, System.currentTimeMillis(), keys.modifiers, keys.keyCode, KeyEvent.CHAR_UNDEFINED,
                ),
            )
        }
    }

    private companion object {
        val FIRST_KEYS: KeyStroke = KeyStroke.getKeyStroke("ctrl alt shift P")
    }
}
