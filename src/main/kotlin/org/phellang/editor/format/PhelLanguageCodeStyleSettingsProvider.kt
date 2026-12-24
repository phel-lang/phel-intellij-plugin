package org.phellang.editor.format

import com.intellij.application.options.IndentOptionsEditor
import com.intellij.application.options.SmartIndentOptionsEditor
import com.intellij.lang.Language
import com.intellij.psi.codeStyle.CodeStyleSettingsCustomizable
import com.intellij.psi.codeStyle.CommonCodeStyleSettings
import com.intellij.psi.codeStyle.LanguageCodeStyleSettingsProvider
import org.phellang.language.infrastructure.PhelLanguage

/** Gives Phel a Code Style page, so indentation is configurable and persists per project. */
class PhelLanguageCodeStyleSettingsProvider : LanguageCodeStyleSettingsProvider() {

    override fun getLanguage(): Language = PhelLanguage

    override fun getIndentOptionsEditor(): IndentOptionsEditor = SmartIndentOptionsEditor()

    override fun customizeDefaults(
        commonSettings: CommonCodeStyleSettings,
        indentOptions: CommonCodeStyleSettings.IndentOptions,
    ) {
        indentOptions.INDENT_SIZE = DEFAULT_INDENT
        indentOptions.CONTINUATION_INDENT_SIZE = DEFAULT_INDENT
        indentOptions.TAB_SIZE = DEFAULT_INDENT
        indentOptions.USE_TAB_CHARACTER = false

        // Zero leaves the blank lines between top-level forms as the author wrote them.
        commonSettings.BLANK_LINES_AROUND_METHOD = 0
        commonSettings.KEEP_BLANK_LINES_IN_CODE = DEFAULT_KEEP_BLANK_LINES
    }

    /** Shows only the options that the formatter honours. */
    override fun customizeSettings(consumer: CodeStyleSettingsCustomizable, settingsType: SettingsType) {
        if (settingsType != SettingsType.BLANK_LINES_SETTINGS) return

        consumer.showStandardOptions("KEEP_BLANK_LINES_IN_CODE", "BLANK_LINES_AROUND_METHOD")
        consumer.renameStandardOption("BLANK_LINES_AROUND_METHOD", "Between top-level forms")
    }

    override fun getCodeSample(settingsType: SettingsType): String = CODE_SAMPLE

    private companion object {
        const val DEFAULT_INDENT = 2

        /** The platform's own default. */
        const val DEFAULT_KEEP_BLANK_LINES = 2

        val CODE_SAMPLE = """
            (ns app.example
              (:require phel.string))

            (defn greet
              "Returns a greeting for the given name."
              [name]
              (let [trimmed (string/trim name)]
                (when (pos? (php/strlen trimmed))
                  (str "Hello, " trimmed))))
        """.trimIndent()
    }
}
