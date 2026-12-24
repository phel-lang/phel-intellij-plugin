package org.phellang.unit.inspection.deprecated

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.phellang.registry.DeprecationInfo
import org.phellang.inspection.deprecated.DeprecationMessageBuilder

class DeprecationMessageBuilderTest {

    @Nested
    inner class Build {

        @Test
        fun `should build message with version and replacement`() {
            val deprecation = DeprecationInfo(version = "0.25.0", replacement = "assoc")

            val message = DeprecationMessageBuilder.build("put", deprecation)

            assertEquals("'put' is deprecated since 0.25.0. Use 'assoc' instead", message)
        }

        @Test
        fun `should build message with version and advice`() {
            val deprecation = DeprecationInfo(version = "PHP 8.6", advice = "consider using spl_object_id() instead")

            val message = DeprecationMessageBuilder.build("php/spl_object_hash", deprecation)

            assertEquals(
                "'php/spl_object_hash' is deprecated since PHP 8.6, consider using spl_object_id() instead", message
            )
        }

        @Test
        fun `should build message with version only`() {
            val deprecation = DeprecationInfo(version = "1.0.0")

            val message = DeprecationMessageBuilder.build("old-func", deprecation)

            assertEquals("'old-func' is deprecated since 1.0.0", message)
        }
    }
}
