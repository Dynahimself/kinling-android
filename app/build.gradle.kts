import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.dyna.kinling"
    compileSdk {
        if (File(System.getenv("ANDROID_HOME"), "platforms/android-36.1").isDirectory) {
            version = release(36) { minorApiLevel = 1 }
        } else {
            version = release(37)
        }
    }
    buildToolsVersion = if (File(System.getenv("ANDROID_HOME"), "build-tools/36.1.0").isDirectory) "36.1.0" else "36.0.0"
    defaultConfig {
        applicationId = namespace
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.2.1"
    }
    buildTypes.getByName("release") {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
    val credentials = File(System.getProperty("user.home"), ".config/kinling/keystore.properties")
    val secret = providers.environmentVariable("KINLING_SIGNING_SECRET").orNull
    if (credentials.isFile && secret != null) {
        val props = Properties().apply { credentials.inputStream().use { load(it) } }
        signingConfigs.create("localRelease") {
            storeFile = file(props.getProperty("storeFile"))
            keyAlias = props.getProperty("keyAlias")
            storePassword = secret
            keyPassword = secret
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("localRelease")
    }
    // Compose ships this prebuilt shared object without a local NDK dependency.
    packaging.jniLibs.keepDebugSymbols += "**/libandroidx.graphics.path.so"
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.maxHeapSize = "1536m"
            // Suites share nothing, so they can run side by side. Gradle's worker limit still applies.
            it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 4).coerceIn(1, 4)
            it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
            it.environment.remove("KINLING_SIGNING_SECRET")
            val folder = if (it.name == "testDebugUnitTest") "screenshots" else "screenshots-${it.name}"
            val screenshots = layout.buildDirectory.dir(folder)
            it.outputs.dir(screenshots)
            it.systemProperty("screenshots", screenshots.get().asFile)
            it.testLogging { events("failed", "standardOut") }
        }
    }
}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    implementation("androidx.work:work-runtime-ktx:2.10.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    // Android supplies org.json. JVM-only tests use its standalone implementation.
    testImplementation("org.json:json:20250517")
    testImplementation("androidx.work:work-testing:2.10.5")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
}

// Keep even the launcher vector's pigments in Palette.kt.
val paletteFile = file("src/main/kotlin/dev/dyna/kinling/ui/theme/Palette.kt")
val iconColors = layout.buildDirectory.dir("generated/iconColors")
val generateIconColors by tasks.registering {
    inputs.file(paletteFile)
    outputs.dir(iconColors)
    doLast {
        val xml = iconColors.get().file("values/pigments.xml").asFile
        xml.parentFile.mkdirs()
        val colors = Regex("""val ([a-z]+) = 0x([0-9A-F]{8})\.toInt""").findAll(paletteFile.readText())
        xml.writeText(colors.joinToString("\n", "<resources>\n", "\n</resources>") {
            """<color name="${it.groupValues[1]}">#${it.groupValues[2]}</color>"""
        })
    }
}
android.sourceSets["main"].res.directories.add(iconColors.get().asFile.absolutePath)
tasks.named("preBuild").configure { dependsOn(generateIconColors) }
