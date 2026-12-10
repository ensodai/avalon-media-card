package org.ensodai.avalonmediacard.arch

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.verify.assertFalse
import kotlin.test.Test

class UiDesignSystemKonsistTest {

    private val presentationUiFiles: List<KoFileDeclaration> by lazy {
        Konsist.scopeFromDirectory("client/src/commonMain/kotlin")
            .files
            .filter { file ->
                val path = file.path
                (path.contains("/presentation/screens/") || path.contains("/presentation/components/")) &&
                    file.text.contains("@Composable") &&
                    !path.endsWith("ViewModel.kt") &&
                    !path.contains("/action/") &&
                    !path.contains("/viewState/") &&
                    !path.contains("/model/")
            }
    }

    @Test
    fun `UI composables never import raw Material3 primitives`() {
        val forbiddenMaterial3Imports = setOf(
            "androidx.compose.material3.Text",
            "androidx.compose.material3.Button",
            "androidx.compose.material3.OutlinedButton",
            "androidx.compose.material3.TextButton",
            "androidx.compose.material3.IconButton",
            "androidx.compose.material3.TextField",
            "androidx.compose.material3.OutlinedTextField",
            "androidx.compose.material3.Switch",
            "androidx.compose.material3.Checkbox",
            "androidx.compose.material3.Surface",
            "androidx.compose.material3.Card"
        )
        presentationUiFiles.assertFalse { file ->
            file.imports.any { it.name in forbiddenMaterial3Imports }
        }
    }

    @Test
    fun `UI screens never import legacy commonComponents AvalonButton or AvalonTextField`() {
        val legacyPrefix = "org.ensodai.avalonmediacard.presentation.screens.commonComponents."
        val forbidden = setOf(
            "${legacyPrefix}AvalonButton",
            "${legacyPrefix}AvalonTextField"
        )
        presentationUiFiles
            .filter { !it.path.contains("/presentation/screens/commonComponents/") }
            .assertFalse { file ->
                file.imports.any { it.name in forbidden }
            }
    }

    @Test
    fun `UI composables never use hardcoded Color hex literals outside player`() {
        val hexColorRegex = Regex("""Color\(0x[0-9A-Fa-f]{6,8}""")
        presentationUiFiles
            .filter { !it.path.contains("/presentation/screens/player/") }
            .assertFalse { file ->
                hexColorRegex.containsMatchIn(file.text)
            }
    }

    @Test
    fun `UI composables never use raw RoundedCornerShape outside player and commonComponents`() {
        presentationUiFiles
            .filter {
                !it.path.contains("/presentation/screens/player/") &&
                    !it.path.contains("/presentation/screens/commonComponents/")
            }
            .assertFalse { file ->
                file.hasImport { it.name == "androidx.compose.foundation.shape.RoundedCornerShape" }
            }
    }

    @Test
    fun `UI composables never use manual fontSize sp outside player`() {
        val fontSizeRegex = Regex("""\bfontSize\s*=\s*\d""")
        presentationUiFiles
            .filter { !it.path.contains("/presentation/screens/player/") }
            .assertFalse { file ->
                fontSizeRegex.containsMatchIn(file.text)
            }
    }

    @Test
    fun `UI screens never use raw clickable modifier bypassing Avalon interactive system`() {
        val clickableRegex = Regex("""\.clickable\s*[({]""")
        presentationUiFiles
            .filter {
                !it.path.contains("/presentation/screens/commonComponents/") &&
                    !it.path.contains("/presentation/screens/player/")
            }
            .assertFalse { file ->
                clickableRegex.containsMatchIn(file.text)
            }
    }

    @Test
    fun `UI composables never import repositories or rpc services directly`() {
        presentationUiFiles
            .filter { !it.path.endsWith("Screen.kt") }
            .assertFalse { file ->
                file.hasImport {
                    it.name.contains(".domain.repository.") ||
                        it.name.contains(".contract.rpc.")
                }
            }
    }

    @Test
    fun `UI composables never hardcode Cyrillic user-facing strings`() {
        val cyrillicInQuotes = Regex(""" "[^"]*[А-Яа-яЁё][^"]*" """.trim())
        val excludedFiles = setOf("DateUtils.kt", "MockPlaybackController.kt", "FocusDomain.kt")
        presentationUiFiles
            .filter { file ->
                !file.path.endsWith("Preview.kt") &&
                    !file.path.endsWith("PreviewMocks.kt") &&
                    excludedFiles.none { file.path.endsWith(it) }
            }
            .assertFalse { file ->
                file.text.lines()
                    .filterNot { line ->
                        val trimmed = line.trim()
                        trimmed.startsWith("//") ||
                            trimmed.startsWith("/*") ||
                            trimmed.startsWith("*") ||
                            trimmed.contains("logger.") ||
                            trimmed.contains("Regex(") ||
                            trimmed.contains(".contains(") ||
                            trimmed.contains("-> MetaSegment.")
                    }
                    .any { line -> cyrillicInQuotes.containsMatchIn(line) }
            }
    }
}
