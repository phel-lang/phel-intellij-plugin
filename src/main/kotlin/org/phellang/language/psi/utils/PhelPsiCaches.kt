package org.phellang.language.psi.utils

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager

/**
 * Only for values computed from the holder's own file: they are dropped when that file changes, and only then.
 * A value that reads another file needs its own dependencies, as in `PhelVendorUtils`.
 */
internal fun <T> cachedPerPsi(holder: PsiElement, key: Key<CachedValue<T>>, compute: () -> T): T =
    CachedValuesManager.getCachedValue(holder, key) {
        CachedValueProvider.Result.create(compute(), holder)
    }
