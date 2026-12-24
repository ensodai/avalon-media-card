package arch.detekt

import dev.detekt.api.Config
import dev.detekt.test.junit.KotlinCoreEnvironmentTest
import dev.detekt.test.lint
import dev.detekt.test.lintWithContext
import dev.detekt.test.utils.KotlinEnvironmentContainer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@KotlinCoreEnvironmentTest
class ArchRulesTest(
    private val env: KotlinEnvironmentContainer,
) {
    @Test
    fun `NoDefaultParameterValues reports default parameter`() {
        val code =
            """
            class Foo(val x: Int = 1)
            """.trimIndent()
        val findings = NoDefaultParameterValues(Config.empty).lint(code)
        assertThat(findings).hasSize(1)
    }

    @Test
    fun `NoNullableTypesInDomain reports nullable property and return type`() {
        val code =
            """
            class Bar(val name: String?) {
                fun find(): Int? = null
            }
            """.trimIndent()
        val findings = NoNullableTypesInDomain(Config.empty).lint(code)
        assertThat(findings).hasSize(2)
    }

    @Test
    fun `NoRawStringInDomain allows value class but reports raw String`() {
        val code =
            """
            @JvmInline
            value class MediaTitle(val raw: String)

            data class MediaItem(val id: String, val title: MediaTitle)

            fun format(title: MediaTitle): MediaTitle {
                val localTemp = title.raw
                return MediaTitle(localTemp)
            }
            """.trimIndent()
        val findings = NoRawStringInDomain(Config.empty).lintWithContext(env, code)
        assertThat(findings).hasSize(1)
    }
}
