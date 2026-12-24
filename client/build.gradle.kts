import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinx.rpc)
    alias(libs.plugins.koin.compiler)
    kotlin("plugin.serialization") version "2.3.21"
}

group = "org.ensodai.avalonmediacard"
version = providers.gradleProperty("app.versionName").getOrElse("1.0.0")

val generateClientVersion = tasks.register("generateClientVersion") {
    val outputDir = layout.buildDirectory.dir("generated/source/clientVersion/commonMain/kotlin")
    val appVersionName = providers.gradleProperty("app.versionName").getOrElse("1.0.0")
    val appVersionCode = providers.gradleProperty("app.versionCode").getOrElse("1")

    inputs.property("versionName", appVersionName)
    inputs.property("versionCode", appVersionCode)
    outputs.dir(outputDir)

    doLast {
        val file = outputDir.get().file("org/ensodai/avalonmediacard/core/AppVersion.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package org.ensodai.avalonmediacard.core

            object AppVersion {
                const val VERSION_NAME: String = "$appVersionName"
                const val VERSION_CODE: Int = $appVersionCode

                val displayVersion: String
                    get() = getPlatformAppVersion()
            }

            expect fun getPlatformAppVersion(): String
            """.trimIndent()
        )
    }
}

kotlin {
    android {
        namespace = "org.ensodai.avalonmediacard.client"
        compileSdk {
            version = release((project.findProperty("android.compileSdk") ?: project.findProperty("app.compileSdk") ?: "37").toString().toInt()) {
                minorApiLevel = (project.findProperty("android.compileSdkMinor") ?: project.findProperty("app.compileSdkMinor") ?: "1").toString().toInt()
            }
        }
        minSdk = (project.findProperty("android.minSdk") ?: project.findProperty("app.minSdk") ?: "26").toString().toInt()
    }

    jvm()

    js {
        browser()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }


    sourceSets {
        all {
            languageSettings.optIn("kotlin.uuid.ExperimentalUuidApi")
        }
        val commonMain by getting {
            kotlin.srcDir(generateClientVersion.map { it.outputs.files.singleFile })
            dependencies {
                api(project(":core:designsystem"))
                api(libs.avalon.core.contract)
            implementation(libs.androidx.datastore.preferences.core)
            implementation(libs.androidx.datastore.core.okio)
            implementation(libs.okio)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.jetbrains.navigation3.ui)
            implementation(libs.lucide.cmp)

            implementation(libs.ktor.client.websockets)
            implementation(libs.kotlinx.rpc.krpc.client)
            implementation(libs.kotlinx.rpc.krpc.ktor.client)
            implementation(libs.kotlinx.rpc.krpc.serialization.json)

            implementation(libs.koin.core)
            implementation(libs.koin.annotations)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)

            implementation(libs.filekit.core)
            implementation(libs.filekit.dialogs.compose)
        }
    }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.kotlinx.coroutines.swing)
            implementation(libs.jna)
            implementation(libs.jna.platform)
            implementation(libs.compose.uiTooling)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.media3.exoplayer)
            implementation(libs.media3.exoplayer.hls)
            implementation(libs.media3.exoplayer.dash)
            implementation(libs.media3.ui)
            implementation(libs.media3.datasource.okhttp)
            implementation(libs.media3.extractor)
            implementation(libs.media3.common)
            compileOnly(files("../libs/media3-decoder-ffmpeg-1.10.1-custom-v7.aar"))
            implementation(libs.media3.avi)
            implementation(libs.mpv.lib)
            implementation(libs.tv.material3)
            implementation(libs.compose.uiTooling)
        }
        jsMain.dependencies {
            implementation(libs.wrappers.browser)
            implementation(
                npm(
                    "playsvideo",
                    "file:${project.projectDir.parentFile.absolutePath}/libs/playsvideo-0.4.7-f2.17.tgz"
                )
            )
            implementation(npm("hls.js", "^1.5.0"))
            implementation(npm("dashjs", "^5.2.1"))
            implementation(npm("mpegts.js", "^1.8.0"))
            implementation(npm("libav.js", "*"))
            implementation(npm("libavjs-webcodecs-polyfill", "*"))
        }
        val wasmJsMain by getting {
            dependencies {
                implementation(
                    npm(
                        "playsvideo",
                        "file:${project.projectDir.parentFile.absolutePath}/libs/playsvideo-0.4.7-f2.17.tgz"
                    )
                )
                implementation(npm("hls.js", "^1.5.0"))
                implementation(npm("dashjs", "^5.2.1"))
                implementation(npm("mpegts.js", "^1.8.0"))
                implementation(npm("libav.js", "*"))
                implementation(npm("libavjs-webcodecs-polyfill", "*"))
            }
        }
    }
}

koinCompiler {
    userLogs = false
    strictSafety = true
}

composeCompiler {
    stabilityConfigurationFiles.add(
        rootProject.layout.projectDirectory.file("config/compose/compose_stability.conf")
    )
    reportsDestination = layout.buildDirectory.dir("compose_compiler")
    metricsDestination = layout.buildDirectory.dir("compose_compiler")
}

compose.resources {
    packageOfResClass = "avalonmediacard.client.generated.resources"
    generateResClass = always
    publicResClass = true
}

tasks.matching { it.name == "copyAndroidMainComposeResourcesToAndroidAssets" }.configureEach {
    val outputDirectory = javaClass.methods
        .firstOrNull { method -> method.name == "getOutputDirectory" }
        ?.invoke(this) as? DirectoryProperty

    outputDirectory?.convention(
        layout.buildDirectory.dir("generated/assets/$name")
    )
}