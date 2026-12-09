import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

val keystoreProps = Properties().apply {
    val propsFile = rootProject.file("keystore.properties")
    if (propsFile.exists()) {
        FileInputStream(propsFile).use { load(it) }
    }
}

val ksPath = keystoreProps.getProperty("storeFile")
    ?: System.getenv("FEIWEN_KEYSTORE_PATH")
    ?: ""
val ksStorePass = keystoreProps.getProperty("storePassword")
    ?: System.getenv("FEIWEN_KEYSTORE_PASS")
    ?: ""
val ksAlias = keystoreProps.getProperty("keyAlias")
    ?: System.getenv("FEIWEN_KEY_ALIAS")
    ?: ""
val ksKeyPass = keystoreProps.getProperty("keyPassword")
    ?: System.getenv("FEIWEN_KEY_PASS")
    ?: ""
val expectedCertSha256 = keystoreProps.getProperty("expectedCertSha256")
    ?: System.getenv("FEIWEN_EXPECTED_CERT_SHA256")
    ?: ""
val hasReleaseSigning = ksPath.isNotBlank() && file(ksPath).exists() &&
    ksStorePass.isNotBlank() && ksAlias.isNotBlank() && ksKeyPass.isNotBlank()

android {
    namespace = "com.lumen.player"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.lumen.player"
        minSdk = 29
        targetSdk = 34
        versionCode = 20
        versionName = "1.3.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        buildConfigField("String", "EXPECTED_CERT_SHA256", "\"$expectedCertSha256\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(ksPath)
                storePassword = ksStorePass
                keyAlias = ksAlias
                keyPassword = ksKeyPass
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    flavorDimensions += "channel"
    productFlavors {
        create("github") {
            dimension = "channel"
            buildConfigField("boolean", "ENABLE_SELF_UPDATE", "true")
        }
        create("play") {
            dimension = "channel"
            buildConfigField("boolean", "ENABLE_SELF_UPDATE", "false")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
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
        isCoreLibraryDesugaringEnabled = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            pickFirsts += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.palette:palette-ktx:1.0.0")

    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Media3 + Jellyfin FFmpeg Audio Decoder
    val media3Version = "1.3.1"
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-session:$media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")
    implementation("androidx.media3:media3-common:$media3Version")
    implementation("org.jellyfin.media3:media3-ffmpeg-decoder:1.3.1+2")

    // Room
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // DataStore & Serialization & Network & Images
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-video:2.7.0")

    // Pure-Java LAME MP3 Encoder for Video-to-MP3 & Ringtone Clipping
    implementation("io.github.raphimc:jump3r:1.0.6")

    // QuickJS JS Sandbox for MusicFree-compatible Audio Source Plugins
    implementation("app.cash.quickjs:quickjs-android:0.9.2")
    testImplementation("junit:junit:4.13.2")
}

// Automatically sync compiled APKs and clean unencrypted source to the local archive folder when present (skipped in CI/other machines).
val localArchiveRoot = file("E:/ai作品")
val localArchiveDir = file("E:/ai作品/飞文播放器-FeiWenPlayer")
val currentVersionName = android.defaultConfig.versionName ?: "1.0.0"

val syncSourceToArchive = tasks.register<Sync>("syncSourceToArchive") {
    onlyIf { localArchiveRoot.exists() }
    from(rootProject.projectDir) {
        exclude(
            ".git/**",
            ".gradle/**",
            ".kotlin/**",
            ".idea/**",
            "build/**",
            "app/build/**",
            "captures/**",
            "local.properties",
            "keystore.properties",
            "**/*.jks",
            "**/*.keystore",
            "**/*.apk",
            "**/*.aab",
            "**/*.hprof"
        )
    }
    into(file("$localArchiveDir/source"))
    doLast {
        println("Synced clean source code to: ${file("$localArchiveDir/source").absolutePath}")
    }
}

fun registerApkSyncTask(
    taskName: String,
    assembleTaskName: String,
    apkRelPath: String,
    suffix: String
) {
    val syncProvider = tasks.register(taskName) {
        onlyIf { localArchiveRoot.exists() }
        doLast {
            val src = layout.buildDirectory.file(apkRelPath).get().asFile
            if (src.exists()) {
                localArchiveDir.mkdirs()
                val dest = file("$localArchiveDir/FeiWen-v${currentVersionName}-$suffix.apk")
                src.copyTo(dest, overwrite = true)
                println("Synced APK to: ${dest.absolutePath}")
            }
        }
    }
    tasks.matching { it.name == assembleTaskName }.configureEach {
        finalizedBy(syncProvider, syncSourceToArchive)
    }
}

registerApkSyncTask(
    taskName = "syncReleaseApkToArchive",
    assembleTaskName = "assembleGithubRelease",
    apkRelPath = "outputs/apk/github/release/app-github-release.apk",
    suffix = "android-release"
)
registerApkSyncTask(
    taskName = "syncDebugApkToArchive",
    assembleTaskName = "assembleGithubDebug",
    apkRelPath = "outputs/apk/github/debug/app-github-debug.apk",
    suffix = "android-debug"
)

val syncPlayAabToArchive = tasks.register("syncPlayAabToArchive") {
    onlyIf { localArchiveRoot.exists() }
    doLast {
        val src = layout.buildDirectory.file("outputs/bundle/playRelease/app-play-release.aab").get().asFile
        if (src.exists()) {
            localArchiveDir.mkdirs()
            val dest = file("$localArchiveDir/FeiWen-v${currentVersionName}-play-release.aab")
            src.copyTo(dest, overwrite = true)
            println("Synced AAB to: ${dest.absolutePath}")
        }
    }
}
tasks.matching { it.name == "bundlePlayRelease" }.configureEach {
    finalizedBy(syncPlayAabToArchive, syncSourceToArchive)
}
