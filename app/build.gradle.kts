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
        // v2.2.0 — BLUR DE PROFUNDIDADE OneUI (contrato do usuário): blur só quando
        // o chat está DESFOCADO (drawer aberto) — histórico cristalino na geração;
        // LiveBlur streaming (respirando/pulso/foco) removido; drawer translúcido
        // sobre o conteúdo borrado; chat vira fonte do Haze → glass do composer
        // borra TEXTO (o gradiente liso do wallpaper era blur invisível).
        // v2.1.2 — CRASH FIX: ConnectionPool(0, 0ns) violava o require do OkHttp 5.
        versionCode = 11
        versionName = "2.2.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Assinatura ESTÁVEL: o keystore mora no repo (app pessoal, fora da Play Store).
    // debug e release assinam com a MESMA chave — atualizar nunca perde token,
    // skins, configs ou widget.
    signingConfigs {
        create("cold") {
            storeFile = rootProject.file("keystores/axionapp.keystore")
            storePassword = "cold-edition"
            keyAlias = "axionapp"
            keyPassword = "cold-edition"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("cold")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("cold")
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

    // Testes JVM do contrato (testDebugUnitTest roda no CI junto dos builds).
    // org.json real no classpath de teste — o android.jar só tem stubs "not mocked".
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
