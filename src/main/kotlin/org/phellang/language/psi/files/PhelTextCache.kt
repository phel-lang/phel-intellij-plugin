package org.phellang.language.psi.files

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiFile
import java.lang.ref.SoftReference

/**
 * What [compute] reads from a file, kept until the text of the file changes. It outlives the parsed file, which the IDE
 * forgets at the next garbage collection when no editor shows it. So the value must not hold PSI.
 */
internal class PhelTextCache<F : PsiFile, T>(name: String, private val compute: (F) -> T) {

    /** The value, with the stamp of the text it was read from. */
    private val key: Key<SoftReference<Pair<Long, T>>> = Key.create(name)

    fun of(file: F): T {
        // A copy, such as the one that completion works on, has no file.
        val virtualFile = file.virtualFile ?: return compute(file)
        // Not the stamp of the PSI file, which counts its own changes and starts again with each new one.
        val stamp = file.viewProvider.modificationStamp
        val kept = virtualFile.getUserData(key)?.get()
        if (kept?.first == stamp) return kept.second

        return compute(file).also { virtualFile.putUserData(key, SoftReference(stamp to it)) }
    }
}
