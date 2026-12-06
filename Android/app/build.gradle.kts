// [Diubah oleh Gemini - 2026-12-06] Konfigurasi Gradle modul :app Stay Pro Android v1.0 (embedded OAuth opsional via env build-time, nol rahasia di Git)
plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

fun escapeBuildConfig(raw: String?): String {
  val safe = (raw ?: "").trim().replace("\\", "\\\\").replace("\"", "\\\"")
  return "\"$safe\""
}

android {
  namespace = "com.staypro.android"
  compileSdk = 35

  defaultConfig {
    applicationId = "com.staypro.android"
    minSdk = 26
    targetSdk = 35
    versionCode = 1
    versionName = "1.0.0"

    // Opsional: ditanam hanya di memori saat build via Android/build-apk.ps1 (kosong di repo Git)
    buildConfigField(
      "String",
      "GOOGLE_CLIENT_ID",
      escapeBuildConfig(System.getenv("STAYPRO_GOOGLE_CLIENT_ID"))
    )
    buildConfigField(
      "String",
      "GOOGLE_CLIENT_SECRET",
      escapeBuildConfig(System.getenv("STAYPRO_GOOGLE_CLIENT_SECRET"))
    )
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.browser)
  implementation(libs.androidx.work.runtime.ktx)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons)
  debugImplementation(libs.androidx.compose.ui.tooling)

  implementation(libs.kotlinx.serialization.json)
  implementation(libs.okhttp)
  implementation(libs.coil.compose)
  implementation(libs.coil.svg)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}
