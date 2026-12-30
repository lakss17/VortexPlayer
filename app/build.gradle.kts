import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

android {
  namespace = "com.vortex.player"
  compileSdk = 37

  defaultConfig {
    applicationId = "com.vortex.player"
    minSdk = 26
    targetSdk = 35
    versionCode = 8
    versionName = "1.0.7"

    buildConfigField("String", "SUPPORT_EMAIL", "\"vortex@loogas.id\"")
    buildConfigField("String", "API_BASE_URL", "\"https://vortex-api.loogas.id\"")

    val googleWebClientId = providers.environmentVariable("VORTEX_GOOGLE_WEB_CLIENT_ID")
      .orElse(providers.gradleProperty("VORTEX_GOOGLE_WEB_CLIENT_ID"))
      .orElse("")
      .get()
      .replace("\"", "\\\"")
    buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")

    ndk {
      abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
    }
  }

  val releaseStorePath = providers.environmentVariable("VORTEX_KEYSTORE_PATH")
    .orElse(providers.gradleProperty("VORTEX_KEYSTORE_PATH"))
    .orNull
  val releaseStorePassword = providers.environmentVariable("VORTEX_KEYSTORE_PASSWORD")
    .orElse(providers.gradleProperty("VORTEX_KEYSTORE_PASSWORD"))
    .orNull
  val releaseKeyAlias = providers.environmentVariable("VORTEX_KEY_ALIAS")
    .orElse(providers.gradleProperty("VORTEX_KEY_ALIAS"))
    .orNull
  val releaseKeyPassword = providers.environmentVariable("VORTEX_KEY_PASSWORD")
    .orElse(providers.gradleProperty("VORTEX_KEY_PASSWORD"))
    .orNull
  val hasReleaseSigning = !releaseStorePath.isNullOrBlank() &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank() &&
    file(releaseStorePath).exists()

  signingConfigs {
    if (hasReleaseSigning) {
      create("release") {
        storeFile = file(releaseStorePath!!)
        storePassword = releaseStorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
        enableV1Signing = true
        enableV2Signing = true
        enableV3Signing = true
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = if (hasReleaseSigning) {
        signingConfigs.getByName("release")
      } else {
        signingConfigs.getByName("debug")
      }
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
    jniLibs {
      useLegacyPackaging = true
    }
  }
}

kotlin {
  compilerOptions {
    jvmTarget.set(JvmTarget.JVM_17)
  }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services.auth)
  implementation(libs.google.identity.googleid)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.serialization.json)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose UI & Material 3
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)

  // Core Universal Video Engine (libmpv + FFmpeg + libass + MediaCodec)
  implementation(libs.libmpv)

  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)
}
