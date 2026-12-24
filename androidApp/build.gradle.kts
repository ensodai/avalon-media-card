import java.net.Inet4Address
import java.net.NetworkInterface

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.koin.compiler)
}

val composeResourcesSourceDir = layout.projectDirectory.dir(
    "../client/build/generated/assets/copyAndroidMainComposeResourcesToAndroidAssets"
)
val composeResourcesOutputRoot = layout.buildDirectory.dir("generated/composeAppAssets")

abstract class SyncComposeResourcesTask : Sync() {
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty
}

fun registerComposeResourcesSyncTask(
    variantName: String,
) = tasks.register(
    "sync${variantName.replaceFirstChar(Char::uppercaseChar)}ComposeResources",
    SyncComposeResourcesTask::class
) {
    dependsOn(project(":client").tasks.named("copyAndroidMainComposeResourcesToAndroidAssets"))
    from(composeResourcesSourceDir)
    outputDir.convention(composeResourcesOutputRoot.map { it.dir(variantName) })
    into(outputDir)
}

val composeResourcesSyncTasks = mutableMapOf<String, TaskProvider<SyncComposeResourcesTask>>()

fun composeResourcesSyncTaskFor(buildType: String): TaskProvider<SyncComposeResourcesTask> =
    composeResourcesSyncTasks.getOrPut(buildType) {
        registerComposeResourcesSyncTask(buildType)
    }

abstract class LocalIpValueSource : ValueSource<String, ValueSourceParameters.None> {
    override fun obtain(): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            for (networkInterface in interfaces) {
                if (networkInterface.isLoopback || !networkInterface.isUp) continue
                val name = networkInterface.name.lowercase()
                if (name.contains("docker") || name.contains("tun") || name.contains("tap") ||
                    name.contains("virbr") || name.contains("br-") || name.contains("veth") ||
                    name.contains("tailscale") || name.contains("vpn") || name.contains("wireguard")
                ) {
                    continue
                }
                for (address in networkInterface.inetAddresses) {
                    if (address is Inet4Address) {
                        val ip = address.hostAddress
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            return ip
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // ignore
        }
        return "10.0.2.2"
    }
}

fun gradleString(name: String, fallback: String? = null, default: String = ""): String =
    providers.gradleProperty(name)
        .orElse(providers.gradleProperty(fallback ?: name))
        .getOrElse(default)

fun gradleInt(name: String, fallback: String? = null, default: Int = 1): Int =
    gradleString(name, fallback, default.toString()).toIntOrNull() ?: default

val androidVersionName = gradleString("android.versionName", fallback = "app.versionName", default = "1.0.0")
val androidVersionCode = gradleInt("android.versionCode", fallback = "app.versionCode", default = 1)
val androidCompileSdk = gradleInt("android.compileSdk", fallback = "app.compileSdk", default = 37)
val androidCompileSdkMinor = gradleInt("android.compileSdkMinor", fallback = "app.compileSdkMinor", default = 1)
val androidMinSdk = gradleInt("android.minSdk", fallback = "app.minSdk", default = 26)
val androidTargetSdk = gradleInt("android.targetSdk", fallback = "app.targetSdk", default = 37)

android {
    namespace = "org.ensodai.avalonmediacard"
    compileSdk {
        version = release(androidCompileSdk) {
            minorApiLevel = androidCompileSdkMinor
        }
    }

    defaultConfig {
        applicationId = "org.ensodai.avalonmediacard"
        minSdk = androidMinSdk
        targetSdk = androidTargetSdk
        versionCode = androidVersionCode
        versionName = androidVersionName
    }

    buildTypes {
        debug {
            versionNameSuffix = "-debug"
            val prodServerUrl = project.findProperty("AVALON_PROD_SERVER_URL") as? String
                ?: System.getenv("AVALON_PROD_SERVER_URL")
                ?: ""
            buildConfigField("String", "SERVER_URL", "\"$prodServerUrl\"")
        }
        // Локальная разработка:
        // - Для стандартного Android Emulator (AVD): http://10.0.2.2:8080 (или ws://10.0.2.2:8080/api/rpc)
        // - Для реального устройства по Wi-Fi: http://<IP_компьютера>:8080 (автоматически вычисляется getLocalIp())
        // - Для реального устройства по USB: выполни `adb reverse tcp:8080 tcp:8080` (таска :androidApp:runDebugLocalSetup),
        //   после чего доступен http://127.0.0.1:8080
        create("debugLocal") {
            initWith(buildTypes.getByName("debug"))
            matchingFallbacks += listOf("debug")
            versionNameSuffix = "-debugLocal"
            val localIp = providers.of(LocalIpValueSource::class) {}.get()
            buildConfigField("String", "SERVER_URL", "\"ws://$localIp:8080/api/rpc\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            versionNameSuffix = "-release"
            val prodServerUrl = project.findProperty("AVALON_PROD_SERVER_URL") as? String
                ?: System.getenv("AVALON_PROD_SERVER_URL")
                ?: ""
            buildConfigField("String", "SERVER_URL", "\"$prodServerUrl\"")
            val keystoreFile = project.findProperty("AVALON_KEYSTORE_FILE") as? String
                ?: System.getenv("AVALON_KEYSTORE_FILE")
            if (keystoreFile != null && file(keystoreFile).exists()) {
                val releaseSigning = signingConfigs.create("release") {
                    storeFile = file(keystoreFile)
                    storePassword = project.findProperty("AVALON_KEYSTORE_PASSWORD") as? String ?: System.getenv("AVALON_KEYSTORE_PASSWORD") ?: ""
                    keyAlias = project.findProperty("AVALON_KEY_ALIAS") as? String ?: System.getenv("AVALON_KEY_ALIAS") ?: ""
                    keyPassword = project.findProperty("AVALON_KEY_PASSWORD") as? String ?: System.getenv("AVALON_KEY_PASSWORD") ?: ""
                }
                signingConfig = releaseSigning
            } else {
                signingConfig = signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            pickFirsts += "lib/**/libc++_shared.so"
        }
    }
}

androidComponents {
    onVariants { variant ->
        val buildType = variant.buildType ?: return@onVariants
        val syncTask = composeResourcesSyncTaskFor(buildType)
        variant.sources.assets?.addGeneratedSourceDirectory(
            syncTask,
            SyncComposeResourcesTask::outputDir
        )
    }
}

dependencies {
    implementation(project(":client"))
    implementation(libs.koinAndroid)
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.runtime)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.mpv.lib)
    implementation(files("../libs/media3-decoder-ffmpeg-1.10.1-custom-v7.aar"))
    debugImplementation(libs.compose.uiTooling)
}

tasks.register<Exec>("runDebugLocalSetup") {
    group = "help"
    description = "Sets up adb reverse for all active emulators to work with local backend on port 8080."
    commandLine("bash", "-c", "adb devices | grep emulator | cut -f1 | xargs -I {} adb -s {} reverse tcp:8080 tcp:8080")
}
