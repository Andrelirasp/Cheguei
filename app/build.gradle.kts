import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "dev.carloslira.cheguei"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.carloslira.cheguei"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "2.0.0"

        buildConfigField("String", "GITHUB_REPO", "\"Andrelirasp/Cheguei\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val storeFilePath = keystoreProperties.getProperty("storeFile")?.trim()
            if (!storeFilePath.isNullOrEmpty()) {
                storeFile = rootProject.file(storeFilePath)
            }
            storePassword = keystoreProperties.getProperty("storePassword")?.trim()
            keyAlias = keystoreProperties.getProperty("keyAlias")?.trim()
            keyPassword = keystoreProperties.getProperty("keyPassword")?.trim()
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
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

    testOptions {
        unitTests.isIncludeAndroidResources = false
    }

    sourceSets {
        getByName("androidTest").assets.srcDirs("$projectDir/schemas")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.maplibre.android)
    implementation(libs.play.services.location)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.room.testing)
}

gradle.taskGraph.whenReady {
    val releaseTaskPattern = Regex("^(assemble|bundle|package).*Release$|^signReleaseBundle$")
    val hasReleasePackagingTask = allTasks.any { releaseTaskPattern.matches(it.name) }
    if (!hasReleasePackagingTask) return@whenReady

    val setupHint =
        "Copy keystore.properties.example to keystore.properties at the repository root and generate " +
            "~/.android/cheguei-release.jks via:\n" +
            "  keytool -genkeypair -v -keystore ~/.android/cheguei-release.jks -alias cheguei " +
            "-keyalg RSA -keysize 2048 -validity 10000"

    if (!keystorePropertiesFile.exists()) {
        throw GradleException(
            "Release signing requires keystore.properties at ${keystorePropertiesFile.absolutePath}.\n$setupHint",
        )
    }

    val requiredKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    val missingKeys = requiredKeys.filter { keystoreProperties.getProperty(it).isNullOrBlank() }
    if (missingKeys.isNotEmpty()) {
        throw GradleException(
            "keystore.properties is missing required non-blank keys: ${missingKeys.joinToString(", ")}.\n$setupHint",
        )
    }

    val storeFilePath = keystoreProperties.getProperty("storeFile").trim()
    val resolvedStoreFile = rootProject.file(storeFilePath)
    if (!resolvedStoreFile.exists()) {
        throw GradleException(
            "Release keystore storeFile does not exist at ${resolvedStoreFile.absolutePath}.\n$setupHint",
        )
    }
}
