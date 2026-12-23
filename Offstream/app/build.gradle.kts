import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The key for release builds, from a file that isn't in git. Without the file they are built unsigned: docs/RELEASE-CHECKLIST.md §2.
val keystore = providers.fileContents(rootProject.layout.projectDirectory.file("keystore.properties")).asText.orNull
    ?.let { text -> Properties().apply { load(text.reader()) } }

fun Properties.required(name: String): String =
    getProperty(name)?.takeIf { it.isNotBlank() } ?: error("$name is missing in keystore.properties")

android {
    namespace = "com.skystone1000.offstream"
    compileSdk { version = release(37) }

    defaultConfig {
        applicationId = "com.skystone1000.offstream"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "2.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystore != null) create("release") {
            storeFile = rootProject.file(keystore.required("storeFile"))
            storePassword = keystore.required("storePassword")
            keyAlias = keystore.required("keyAlias")
            keyPassword = keystore.required("keyPassword")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    sourceSets.getByName("androidTest").assets.srcDir("src/test/resources") // The small songs that both kinds of tests edit.
    testOptions { unitTests.isReturnDefaultValues = true } // Lets tests run code that writes to the log.
}

kotlin { jvmToolchain(17) }

// PrivacyPolicyTest reads the policy that the app links to, so the tests run again when it changes or moves.
tasks.withType<Test>().configureEach { inputs.files(rootProject.file("../Assets/play-store/05-listing-text/PRIVACY-POLICY.md")) }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.text.google.fonts)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.navigationevent.compose) // The bars follow a back gesture.

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.ui)
    implementation(libs.media3.inspector)
    implementation(libs.palette)

    implementation(libs.datastore)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.compose.ui.test.accessibility)
    androidTestImplementation(libs.espresso.core) // The one that Compose brings doesn't run on Android 16.
    debugImplementation(libs.compose.ui.test.manifest)
}
