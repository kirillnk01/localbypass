import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val abis = listOf("arm64-v8a", "armeabi-v7a")

// Подпись релиза: данные ключа лежат в keystore.properties в корне проекта (файл не попадает в git).
// Инструкция: BUILD.md
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.localbypass.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.localbypass.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 19
        versionName = "1.12.3"
        ndk {
            abiFilters.addAll(abis)
        }
    }

    signingConfigs {
        create("release") {
            if (keystoreProps.isNotEmpty()) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystoreProps.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // JNA нужна, чтобы вызывать C-экспорты libtgwsproxy.so (как это делает tg-ws-proxy-android)
    implementation("net.java.dev.jna:jna:5.14.0@aar")
    // Генерация QR-кода для ссылки Telegram
    implementation("com.google.zxing:core:3.5.3")
    debugImplementation("androidx.compose.ui:ui-tooling")
}

// hev-socks5-tunnel собирается ndk-build (как в ByeByeDPI).
// ndk-build пишет во временную папку build/intermediates/ndkLibs, а НЕ в src/main/jniLibs:
// раньше он работал прямо в jniLibs и мог затирать готовые библиотеки.
tasks.register<Exec>("runNdkBuild") {
    group = "build"
    val ndkDir = android.ndkDirectory
    executable = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
        "$ndkDir\\ndk-build.cmd"
    } else {
        "$ndkDir/ndk-build"
    }
    setArgs(
        listOf(
            "NDK_PROJECT_PATH=build/intermediates/ndkBuild",
            "NDK_LIBS_OUT=build/intermediates/ndkLibs",
            "APP_BUILD_SCRIPT=src/main/jni/Android.mk",
            "NDK_APPLICATION_MK=src/main/jni/Application.mk"
        )
    )
}

// Копируем в jniLibs только libhev-socks5-tunnel.so. Copy ничего не удаляет:
// libtgwsproxy.so и остальные готовые библиотеки остаются на месте.
tasks.register<Copy>("copyHevLib") {
    dependsOn("runNdkBuild")
    from("build/intermediates/ndkLibs") {
        include("**/libhev-socks5-tunnel.so")
    }
    into("src/main/jniLibs")
}

tasks.named("preBuild") {
    dependsOn("copyHevLib")
}
