package org.ensodai.avalonmediacard.arch

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.properties
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import kotlin.test.Test

class AvalonArchitectureKonsistTest {

    private val productionScope = Konsist.scopeFromProduction()

    @Test
    fun `commonMain code never references Dispatchers IO`() {
        Konsist.scopeFromSourceSet("commonMain")
            .files
            .assertFalse { file ->
                file.text.contains("Dispatchers.IO")
            }
    }

    @Test
    fun `production code never uses GlobalScope`() {
        productionScope
            .files
            .assertFalse { file ->
                file.text.contains("GlobalScope")
            }
    }

    @Test
    fun `production code never uses legacy exposed 0_x packages`() {
        productionScope
            .files
            .assertFalse { file ->
                file.hasImport { it.name.startsWith("org.jetbrains.exposed.sql.") }
            }
    }

    @Test
    fun `production code never uses legacy kotlinx datetime Instant or Clock`() {
        productionScope
            .files
            .assertFalse { file ->
                file.hasImport {
                    it.name == "kotlinx.datetime.Instant" || it.name == "kotlinx.datetime.Clock"
                }
            }
    }

    @Test
    fun `UiState classes do not declare mutable var properties`() {
        productionScope
            .classes()
            .withNameEndingWith("UiState")
            .assertTrue { clazz ->
                clazz.properties().none { it.isVar }
            }
    }
}
