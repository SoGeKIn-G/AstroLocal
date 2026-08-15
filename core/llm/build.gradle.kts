import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// AGP 9 has built-in Kotlin support, so no `kotlin-android` plugin is applied here.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.astrolocal.core.llm"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":core:model"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // On-device inference. Weights are never bundled — a quantised model is 0.5–2.5GB, far
    // past any APK limit — so ModelManager imports or downloads them at runtime and
    // TemplateNarrator answers until one is present.
    implementation(libs.mediapipe.tasks.genai)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
}
