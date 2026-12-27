package org.phellang.integration.php

import com.intellij.psi.PsiElement
import org.phellang.integration.refactoring.PhelEditorRenameTestCase
import org.phellang.language.psi.references.PhpIndexBridge

/** For the tests of `./gradlew testWithPhp`, which has the PHP plugin. The project has the class `App\Foo`. */
abstract class PhpClassTestCase : PhelEditorRenameTestCase() {

    override fun setUp() {
        super.setUp()
        myFixture.addFileToProject(
            "src/Foo.php",
            """
                <?php
                namespace App;
                class Foo {
                    const LIMIT = 1;
                    public static ${'$'}count = 0;
                    public ${'$'}size;
                    private static ${'$'}cache = [];
                    public function __construct(${'$'}size = 1) {}
                    public static function create(int ${'$'}size, ${'$'}unit = 'cm') {}
                    public function area() {}
                    private static function hidden() {}
                }
            """.trimIndent(),
        )
    }

    protected fun phpClass(name: String): PsiElement = PhpIndexBridge.findClassesByFqn(project, name).single()

    /** [name] is written as in Phel: `$count` and `.area`. */
    protected fun memberOfFoo(name: String): PsiElement =
        PhpIndexBridge.findMemberInClass(phpClass("\\App\\Foo"), name).single()
}
