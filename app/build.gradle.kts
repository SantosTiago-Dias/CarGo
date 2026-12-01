import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.cargo"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.cargo"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // The Groq key lives in local.properties (git-ignored) so it never goes to GitHub
        val localProps = Properties().apply {
            rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
        }
        val groqKey = localProps.getProperty("GROQ_API_KEY") ?: System.getenv("GROQ_API_KEY") ?: ""
        buildConfigField("String", "GROQ_API_KEY", "\"$groqKey\"")

        // Password hashing parameters: local.properties, then env, then the shared values in gradle.properties.
        // Without the exact values nobody could log in, so fail the build instead.
        listOf("PASSWORD_SIGNER_KEY", "PASSWORD_SALT_SEPARATOR", "PASSWORD_SALT").forEach { name ->
            val value = localProps.getProperty(name) ?: System.getenv(name)
                ?: providers.gradleProperty(name).orNull
                ?: throw GradleException("Missing $name in gradle.properties or local.properties")
            buildConfigField("String", name, "\"$value\"")
        }
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    // Firebase (BoM first, no versions on the libraries)
    implementation(platform("com.google.firebase:firebase-bom:34.0.0"))
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.preference)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.analytics)
    implementation("com.google.firebase:firebase-storage")
    implementation(libs.play.services.location)
    implementation(libs.play.services.maps)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.1")
    implementation("org.bouncycastle:bcprov-jdk18on:1.78.1")
    implementation("org.osmdroid:osmdroid-android:6.1.20")
    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)

    // AndroidX
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.material)

    // Networking
    implementation(libs.okhttp)
    implementation(libs.json)
    implementation(libs.volley)

    // Camera
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // Tests
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}