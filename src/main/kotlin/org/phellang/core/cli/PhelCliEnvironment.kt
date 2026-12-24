package org.phellang.core.cli

import com.intellij.util.EnvironmentUtil

/**
 * The environment to start `phel` with. `vendor/bin/phel` is a PHP script (`#!/usr/bin/env php`), so it needs
 * `php` on the `PATH`. An IDE started from the Dock or Finder on macOS has only `/usr/bin:/bin:/usr/sbin:/sbin`
 * there, without a `php` from Homebrew, Herd, asdf or mise.
 */
object PhelCliEnvironment {

    fun loginShellEnvironment(): Map<String, String> = EnvironmentUtil.getEnvironmentMap()
}
