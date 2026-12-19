plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.suxddev.axion"
    // Compose 1.13 / material3 1.5 / Haze 2.2 exigem android-37.1+ para COMPILAR.
    // targetSdk continua 36 (comportamento de runtime) e minSdk 31 (Android 12).
    // Versões MINOR de SDK usam compileSdkMinor (37 + minor 2 = android-37.2).
    // (compileSdkExtension é para SDK extensions, outra linhagem de versão — não serve.)
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.suxddev.axion"
        minSdk = 31
        targetSdk = 36

        // Versão única do app: SÓ aqui. README e CONTEXT referenciam este valor.
        // v2.1.0 "EXPRESSIVE" — 8 skins (Z.ai, ZCode, Kimi, Qwen), Live Blur OneUI,
        // Terminal, Modo Code (Codex/Claude/Qwen designs), MCPs/Skills/Plugins,
        // ícone novo, animações springs, auto-resume do stream.
        versionCode = 7
        versionName = "2.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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

    // Built-in Kotlin do AGP 9: jvmTarget defaulta para compileOptions.targetCompatibility (17).
    // Não existe mais bloco kotlin-android para configurar aqui.

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.foundation)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.okhttp)
    implementation(libs.okhttp.sse)

    implementation(libs.haze)
    implementation(libs.haze.blur)

    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    // Testes JVM do contrato (testDebugUnitTest roda no CI junto do assembleDebug).
    // org.json real no classpath de teste — o android.jar só tem stubs "not mocked".
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
