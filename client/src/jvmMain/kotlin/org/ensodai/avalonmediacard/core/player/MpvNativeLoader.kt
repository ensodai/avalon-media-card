package org.ensodai.avalonmediacard.core.player

import org.ensodai.avalonmediacard.contract.logging.AppLogging

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Platform
import java.io.File

private val mpvLogger = AppLogging.logger("MpvNativeLoader")

internal object MpvNativeLoader {

    private const val WINDOWS_LC_NUMERIC = 4
    private const val POSIX_LC_NUMERIC = 1

    interface LibC : Library {
        fun setlocale(category: Int, locale: String): String?

        companion object {
            val INSTANCE: LibC? by lazy {
                loadLibC()
            }

            fun initLocale() {
                try {
                    val lcNumeric =
                        if (Platform.isWindows()) WINDOWS_LC_NUMERIC else POSIX_LC_NUMERIC
                    val _ = INSTANCE?.setlocale(lcNumeric, "C")
                    mpvLogger.d { "[MPV] Initialized LC_NUMERIC locale to C" }
                } catch (e: UnsatisfiedLinkError) {
                    mpvLogger.d { "[LibC] Failed to setlocale: ${e.message.orEmpty()}" }
                } catch (e: SecurityException) {
                    mpvLogger.d { "[LibC] Failed to setlocale: ${e.message.orEmpty()}" }
                }
            }

            private fun loadLibC(): LibC? = try {
                val libName = if (Platform.isWindows()) "msvcrt" else "c"
                Native.load(libName, LibC::class.java)
            } catch (e: UnsatisfiedLinkError) {
                mpvLogger.d { "[LibC] Failed to load libc: ${e.message.orEmpty()}" }
                null
            } catch (e: SecurityException) {
                mpvLogger.d { "[LibC] Failed to load libc: ${e.message.orEmpty()}" }
                null
            }
        }
    }

    fun load(): MpvNative {
        val state = LoaderState()
        return tryLoadFromEnv(state)
            ?: tryLoadFromLocalDirs(state)
            ?: tryLoadFromResources(state)
            ?: tryLoadSystemLibrary(state)
            ?: throw IllegalStateException(buildMissingLibraryMessage(), state.lastError)
    }

    private class LoaderState {
        var lastError: Throwable? = null
    }

    private fun tryLoadPath(path: String, label: String, state: LoaderState): MpvNative? = try {
        val loaded = Native.load(path, MpvNative::class.java)
        mpvLogger.d { "[MPV] Successfully loaded from $label: $path" }
        loaded
    } catch (e: UnsatisfiedLinkError) {
        mpvLogger.d { "[MPV] Failed to load from $label ($path): ${e.message.orEmpty()}" }
        state.lastError = e
        null
    } catch (e: SecurityException) {
        mpvLogger.d { "[MPV] Access denied loading $label ($path): ${e.message.orEmpty()}" }
        state.lastError = e
        null
    } catch (e: IllegalArgumentException) {
        mpvLogger.d { "[MPV] Invalid library path $label ($path): ${e.message.orEmpty()}" }
        state.lastError = e
        null
    }

    private fun tryLoadFromEnv(state: LoaderState): MpvNative? {
        val customEnvPath =
            System.getenv("MPV_LIB_PATH") ?: System.getProperty("mpv.lib.path")
        val customFile = customEnvPath?.takeIf { it.isNotBlank() }?.let(::File)
        return if (customFile != null && customFile.exists()) {
            tryLoadPath(customFile.absolutePath, "MPV_LIB_PATH", state)
        } else {
            null
        }
    }

    private fun tryLoadFromLocalDirs(state: LoaderState): MpvNative? {
        val candidates = when {
            Platform.isWindows() -> listOf(
                File("mpv-libs/win32-x86-64/mpv-2.dll"),
                File("mpv-libs/win32-x86-64/libmpv-2.dll"),
                File("mpv-libs/mpv-2.dll"),
                File("mpv-2.dll")
            )
            Platform.isLinux() -> listOf(
                File("mpv-libs/linux-x86-64/libmpv.so.2"),
                File("mpv-libs/linux-x86-64/libmpv.so"),
                File("mpv-libs/libmpv.so.2"),
                File("mpv-libs/libmpv.so"),
                File("libmpv.so.2"),
                File("libmpv.so")
            )
            else -> emptyList()
        }
        for (file in candidates) {
            if (!file.exists()) continue
            tryLoadPath(file.absolutePath, "local directory", state)?.let { return it }
        }
        return null
    }

    private fun tryLoadFromResources(state: LoaderState): MpvNative? {
        val resourcePaths = when {
            Platform.isWindows() -> listOf("win32-x86-64/mpv-2.dll", "win32-x86-64/libmpv-2.dll")
            Platform.isLinux() -> listOf("linux-x86-64/libmpv.so.2", "linux-x86-64/libmpv.so")
            else -> emptyList()
        }
        return resourcePaths.firstNotNullOfOrNull { resPath -> tryLoadSingleResource(resPath, state) }
    }

    private fun tryLoadSingleResource(resPath: String, state: LoaderState): MpvNative? = try {
        val extractedFile = Native.extractFromResourcePath(resPath, MpvNative::class.java.classLoader)
        if (extractedFile != null && extractedFile.exists()) {
            tryLoadPath(extractedFile.absolutePath, "bundled resources ($resPath)", state)
        } else {
            null
        }
    } catch (e: UnsatisfiedLinkError) {
        state.lastError = e
        null
    } catch (e: java.io.IOException) {
        state.lastError = e
        null
    } catch (e: IllegalStateException) {
        state.lastError = e
        null
    } catch (e: SecurityException) {
        state.lastError = e
        null
    }

    private fun tryLoadSystemLibrary(state: LoaderState): MpvNative? {
        val libNames =
            listOf("mpv", "mpv-2", "mpv-1", "libmpv", "libmpv.so.2", "libmpv.so.1", "libmpv.so")
        for (name in libNames) {
            tryLoadPath(name, "system native library", state)?.let { return it }
        }
        return null
    }

    private fun buildMissingLibraryMessage(): String {
        val divider =
            "================================================================================"
        val instructions = when {
            Platform.isLinux() -> """
                How to fix on Linux:
                1. Install via package manager:
                   - Ubuntu / Debian / Mint : sudo apt install libmpv2 libmpv-dev
                   - Arch / Manjaro         : sudo pacman -S mpv
                   - Fedora / RHEL          : sudo dnf install mpv-libs
                   - openSUSE               : sudo zypper install libmpv2
                2. OR put libmpv.so.2 in './mpv-libs/linux-x86-64/' or 'resources/linux-x86-64/'
                3. OR set environment variable: export MPV_LIB_PATH=/path/to/libmpv.so.2
            """.trimIndent()
            Platform.isWindows() -> """
                How to fix on Windows:
                1. Ensure mpv-2.dll is in 'resources/win32-x86-64/' or './mpv-libs/win32-x86-64/'
                2. OR set environment variable: set MPV_LIB_PATH=C:\path\to\mpv-2.dll
            """.trimIndent()
            else -> "Install libmpv for your platform or set MPV_LIB_PATH."
        }
        return """
            $divider
            [MPV Error] Failed to load native libmpv library.
            $instructions
            $divider
        """.trimIndent()
    }
}
