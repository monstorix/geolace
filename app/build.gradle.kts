import java.io.File
import java.net.URI

val recordTutorials = System.getenv("GEOLACE_RECORD_TUTORIALS") == "1"

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.monstorix.geolace"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.monstorix.geolace"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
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
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Keep Robolectric's SDK jar cache inside the project so the
                // test JVM never depends on a writable home directory.
                val robolectricHome = rootProject.layout.projectDirectory
                    .dir(".robolectric-home").asFile.absolutePath
                it.doFirst { File(robolectricHome).mkdirs() }
                it.systemProperty("user.home", robolectricHome)
                it.systemProperty("geolace.recordTutorials", recordTutorials.toString())
                it.systemProperty(
                    "geolace.tutorialOutput",
                    System.getenv("GEOLACE_TUTORIAL_OUT")
                        ?: rootProject.layout.projectDirectory
                            .dir("build/tutorial-frames").asFile.absolutePath
                )
                if (!recordTutorials) {
                    it.exclude("**/tutorial/TutorialRecorderTest.class")
                }
                it.outputs.upToDateWhen { !recordTutorials }
                val proxy = System.getenv("https_proxy")
                    ?: System.getenv("http_proxy")
                if (!proxy.isNullOrBlank()) {
                    val uri = URI(proxy)
                    if (uri.host != null && uri.port > 0) {
                        it.systemProperty("http.proxyHost", uri.host)
                        it.systemProperty("http.proxyPort", uri.port.toString())
                        it.systemProperty("https.proxyHost", uri.host)
                        it.systemProperty("https.proxyPort", uri.port.toString())
                    }
                }
            }
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("com.google.code.gson:gson:2.11.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    // Compose UI tests run TestScope in the target app's classloader. The target app already
    // ships kotlinx-coroutines; without the test ServiceLoader provider its exception-handler
    // initialization cannot find the test collector. Keep this debug-only so release is unaffected.
    debugImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
}
