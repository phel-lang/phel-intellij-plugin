package org.phellang.integration.refactoring

import com.intellij.testFramework.EditorTestUtil.CARET_TAG
import org.phellang.integration.PhelIntegrationTestCase

/** A rename of a namespace or of an alias, whose uses have it before the `/`. */
class PhelQualifierRenameTest : PhelIntegrationTestCase() {

    fun testRenamingANamespaceChangesItsFullName() {
        assertRenamed(
            "app.tools",
            "(ns <caret>app.main)\n(defn run [x] x)\n(app.main/run 1)\n" to
                    "(ns app.tools)\n(defn run [x] x)\n(app.tools/run 1)\n",
            "(ns app.a (:require app.main))\n[(app.main/run 1) #'app.main/run 'app.main/run]\n" to
                    "(ns app.a (:require app.tools))\n[(app.tools/run 1) #'app.tools/run 'app.tools/run]\n",
            "(ns app.b)\n(app.main/run 1)\n" to "(ns app.b)\n(app.tools/run 1)\n",
        )
    }

    fun testRenamingANamespaceChangesTheLastPartWhereThatIsItsAlias() {
        assertRenamed(
            "app.tools",
            "(ns <caret>app.main)\n(defn run [x] x)\n" to "(ns app.tools)\n(defn run [x] x)\n",
            "(ns app.a (:require app.main))\n(main/run ::main/key)\n" to
                    "(ns app.a (:require app.tools))\n(tools/run ::tools/key)\n",
            // It joins `app.a`, so it has the requires of the file above.
            "(in-ns app.a)\n(main/run 2)\n" to "(in-ns app.a)\n(tools/run 2)\n",
        )
    }

    fun testRenamingANamespaceLeavesItsAliasesAlone() {
        assertRenamed(
            "app.tools",
            "(ns <caret>app.main)\n(defn run [x] x)\n" to "(ns app.tools)\n(defn run [x] x)\n",
            "(ns app.a (:require app.main :as m))\n(m/run ::m/key)\n" to
                    "(ns app.a (:require app.tools :as m))\n(m/run ::m/key)\n",
            "(ns app.b (:require [app.main :as main]))\n(main/run ::main/key)\n" to
                    "(ns app.b (:require [app.tools :as main]))\n(main/run ::main/key)\n",
        )
    }

    fun testRenamingANamespaceLeavesOtherNamesAlone() {
        val otherNamespace = "(ns lib.main)\n(defn run [x] x)\n"
        val callsTheOther = "(ns app.a (:require lib.main))\n(main/run ::main/key)\n(lib.main/run :app.main/key)\n"
        val hasALocal = "(ns app.b (:require app.main :as m))\n(let [main 1] (php/strlen main))\n"

        assertRenamed(
            "app.tools",
            "(ns <caret>app.main)\n(defn main [] 1)\n(main)\n" to "(ns app.tools)\n(defn main [] 1)\n(main)\n",
            otherNamespace to otherNamespace,
            callsTheOther to callsTheOther,
            hasALocal to hasALocal.replace("app.main", "app.tools"),
        )
    }

    fun testRenamingANamespaceThatIsSpelledInTwoWays() {
        assertRenamed(
            "app.tools",
            "(ns <caret>app\\main)\n(defn run [x] x)\n" to "(ns app.tools)\n(defn run [x] x)\n",
            "(ns app.a (:require app.main))\n(app.main/run (app\\main/run 1))\n" to
                    "(ns app.a (:require app.tools))\n(app.tools/run (app.tools/run 1))\n",
        )
    }

    fun testRenamingANamespaceFromAUse() {
        for (use in listOf("<caret>main/run", "main<caret>/run", "app.m<caret>ain/run", "::m<caret>ain/run")) {
            assertRenamed(
                "app.tools",
                "(ns app.main)\n(defn run [x] x)\n" to "(ns app.tools)\n(defn run [x] x)\n",
                "(ns app.a (:require app.main))\n[$use main/run]\n" to
                        "(ns app.a (:require app.tools))\n[${use.replace("<caret>", "").replace("main", "tools")} tools/run]\n",
            )
        }
    }

    fun testRenamingANamespaceOfOnePart() {
        assertRenamed(
            "app.main",
            "(ns <caret>main)\n(defn run [x] x)\n" to "(ns app.main)\n(defn run [x] x)\n",
            // Without a require only the full name works.
            "(ns a)\n(main/run 1)\n" to "(ns a)\n(app.main/run 1)\n",
            "(ns b (:require main))\n::main/key\n" to "(ns b (:require app.main))\n::main/key\n",
        )
    }

    fun testRenamingANamespaceWhoseOldNameIsDiscarded() {
        assertRenamed(
            "app.tools",
            "(ns #_old.name app.main)\n" to "(ns #_old.name app.tools)\n",
            "(ns app.a (:require <caret>app.main))\n" to "(ns app.a (:require app.tools))\n",
        )
    }

    fun testRenamingAnAliasChangesItsUses() {
        val otherFile = "(ns app.b (:require app.util :as u))\n(u/run 1)\n"

        assertRenamed(
            "util",
            "(ns app.util)\n(defn run [x] x)\n" to "(ns app.util)\n(defn run [x] x)\n",
            "(ns app.a (:require app.util :as <caret>u))\n(u/run ::u/key '::u/key)\n[#'u/run 'u/run `(u/run ~x)]\n" to
                    "(ns app.a (:require app.util :as util))\n(util/run ::util/key '::util/key)\n[#'util/run 'util/run `(util/run ~x)]\n",
            "(in-ns app.a)\n(u/run 2)\n" to "(in-ns app.a)\n(util/run 2)\n",
            otherFile to otherFile,
        )
    }

    fun testRenamingAnAliasOfAVectorSpec() {
        assertRenamed(
            "util",
            "(ns app.a (:require [app.util :refer [x] :as <caret>u]))\n(u/run 1)\n" to
                    "(ns app.a (:require [app.util :refer [x] :as util]))\n(util/run 1)\n",
        )
    }

    /** The compiler splits a name at the first `/`. */
    fun testRenamingAnAliasBeforeANameWithASlash() {
        assertRenamed(
            "core",
            "(ns app.a (:require phel.core :as <caret>c))\n(c// 4 2)\n'c/a/b\n" to
                    "(ns app.a (:require phel.core :as core))\n(core// 4 2)\n'core/a/b\n",
        )
    }

    fun testRenamingAnAliasToANameWithADot() {
        assertRenamed(
            "my.util",
            "(ns app.a (:require app.util :as <caret>u))\n(u/run ::u/key)\n" to
                    "(ns app.a (:require app.util :as my.util))\n(my.util/run ::my.util/key)\n",
        )
    }

    fun testRenamingAnAliasLeavesOtherNamesAlone() {
        val body = "(def u 1)\n(defn f [{:keys [u/id]}] [u id :u/key (php/strlen u)])\n"

        assertRenamed(
            "util",
            "(ns app.a (:require app.util :as <caret>u))\n$body" to "(ns app.a (:require app.util :as util))\n$body",
        )
    }

    fun testRenamingADefinitionLeavesAnAliasOfItsNameAlone() {
        for (spec in listOf("app.util :as u", "[app.util :as u]", "#_[app.util :as u] app.util :as u")) {
            assertRenamed(
                "one",
                "(ns app.a (:require $spec))\n(defn <caret>u [] 1)\n(u/run (u))\n" to
                        "(ns app.a (:require $spec))\n(defn one [] 1)\n(u/run (one))\n",
            )
        }
    }

    fun testANamespaceAndADefinitionOfTheSameName() {
        val body = "(def config 1)\n(println config)\n"

        assertRenamed("settings", "(ns <caret>config)\n$body" to "(ns settings)\n$body")
        assertRenamed(
            "settings",
            "(ns config)\n(def <caret>config 1)\n(println config)\n" to "(ns config)\n(def settings 1)\n(println settings)\n",
        )
        assertRenamed(
            "reader",
            "(ns app.main (:require [<caret>loader :as l]))\n(def loader 1)\n(println loader)\n" to
                    "(ns app.main (:require [reader :as l]))\n(def loader 1)\n(println loader)\n",
        )
    }

    /** Renames what is at the caret, and compares each file with what it was to become. */
    private fun assertRenamed(newName: String, vararg files: Pair<String, String>) {
        // The file with the caret goes last, so that it is the one in the editor.
        val renamed = files.withIndex().sortedBy { CARET_TAG in it.value.first }
            .map { (i, file) -> myFixture.configureByText("file$i.phel", file.first) to file.second }

        myFixture.renameElementAtCaret(newName)

        assertEquals(renamed.joinToString("\n") { it.second }, renamed.joinToString("\n") { it.first.text })
    }
}
