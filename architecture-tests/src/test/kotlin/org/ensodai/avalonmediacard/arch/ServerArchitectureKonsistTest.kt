package org.ensodai.avalonmediacard.arch

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.verify.assertFalse
import kotlin.test.Test

private val LOCAL_JSON_REGEX = Regex("""\bJson\s*\{""")
private val BARE_RUN_CATCHING_REGEX = Regex("""\brunCatching\s*[({]""")
private val CYRILLIC_STRING_LITERAL_REGEX = Regex(""""[^"]*[А-Яа-яЁё][^"]*"""")
private val RAW_MEDIA_TYPE_COMPARE_REGEX = Regex("""==\s*"(?:movie|tv)"|equals\(\s*"(?:movie|tv)"""")
private val SOURCE_WIRE_PREFIX_REGEX = Regex(""""(?:builtin:|custom:)"""")

class ServerArchitectureKonsistTest {

    private val serverFiles: List<KoFileDeclaration> by lazy {
        Konsist.scopeFromDirectory("server/src/main/kotlin").files
    }

    private val clientFiles: List<KoFileDeclaration> by lazy {
        Konsist.scopeFromDirectory("client/src/commonMain/kotlin").files
    }

    private val aiServerFiles: List<KoFileDeclaration> by lazy {
        serverFiles.filter { it.path.contains("/feature/aiRecommendations/") }
    }

    @Test
    fun `server production code never creates ad-hoc Json instances`() {
        serverFiles.assertFalse { file ->
            file.text.contains(LOCAL_JSON_REGEX)
        }
    }

    @Test
    fun `client production code outside RPC transport never creates ad-hoc Json instances`() {
        clientFiles
            .filterNot { it.path.endsWith("/data/rpc/RpcConnectionManager.kt") }
            .assertFalse { file ->
                file.text.contains(LOCAL_JSON_REGEX)
            }
    }

    @Test
    fun `server and client production code never use bare stdlib runCatching`() {
        (serverFiles + clientFiles).assertFalse { file ->
            file.text.contains(BARE_RUN_CATCHING_REGEX)
        }
    }

    @Test
    fun `aiRecommendations server feature never hardcodes Cyrillic string literals`() {
        aiServerFiles.assertFalse { file ->
            nonCommentLines(file).any { line -> CYRILLIC_STRING_LITERAL_REGEX.containsMatchIn(line) }
        }
    }

    @Test
    fun `aiRecommendations server code parses TMDB mediaType strings only in TmdbEntityTypeParser`() {
        aiServerFiles
            .filterNot { it.path.endsWith("/domain/TmdbEntityTypeParser.kt") }
            .assertFalse { file ->
                nonCommentLines(file).any { line -> RAW_MEDIA_TYPE_COMPARE_REGEX.containsMatchIn(line) }
            }
    }

    @Test
    fun `aiRecommendations server code encapsulates source wire prefixes in AiInputSourceModels`() {
        aiServerFiles
            .filterNot { it.path.endsWith("/domain/AiInputSourceModels.kt") }
            .assertFalse { file ->
                nonCommentLines(file).any { line -> SOURCE_WIRE_PREFIX_REGEX.containsMatchIn(line) }
            }
    }

    private fun nonCommentLines(file: KoFileDeclaration): List<String> =
        file.text.lineSequence()
            .map { it.trim() }
            .filterNot { it.startsWith("//") || it.startsWith("*") || it.startsWith("/*") }
            .toList()
}
