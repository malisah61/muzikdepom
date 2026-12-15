import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Her yayında büyüsün ki telefon yeni APK'yı güncelleme olarak tanısın.
val surum = (System.getenv("SURUM_NO") ?: "1").toInt()

android {
    namespace = "com.mehmetalisahin.muzikdepom"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mehmetalisahin.muzikdepom"
        minSdk = 26
        targetSdk = 36
        versionCode = surum
        versionName = "1.0.$surum"
        buildConfigField("boolean", "SAHTE_YOUTUBE", "false")
    }

    signingConfigs {
        // APK'lar birbirinin üstüne kurulabilsin diye sabit anahtar. Play Store için ayrı anahtar kullan.
        create("depo") {
            storeFile = rootProject.file("imza/muzikdepom.keystore")
            storePassword = "muzikdepom"
            keyAlias = "depo"
            keyPassword = "muzikdepom"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("depo")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("depo")
        }
        // Yalnızca emülatör denemesi için: YouTube, bulut sunucularına video vermiyor ("robot olmadığını doğrula").
        // İki oynatıcı arasındaki geçişler taklit bir oynatıcıyla sınanır. Telefona bu derleme gitmez.
        create("deneme") {
            initWith(getByName("release"))
            applicationIdSuffix = ".deneme"
            matchingFallbacks += "release"
            buildConfigField("boolean", "SAHTE_YOUTUBE", "true")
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

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.version")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=kotlinx.coroutines.FlowPreview",
        )
    }
}

dependencies {
    implementation(libs.core)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.hls)
    implementation(libs.media3.session)
    implementation(libs.media3.okhttp)

    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)

    testImplementation(libs.junit)
}
