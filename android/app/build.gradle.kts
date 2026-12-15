plugins {
    id("com.android.application")
    id("dev.flutter.flutter-gradle-plugin")
}

android {
    namespace = "com.pocketlinux.pocket_linux"
    compileSdk = 36
    ndkVersion = "28.2.13676358"
    packaging {
        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols += "**/libpocket_*.so"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = providers.gradleProperty("pocketApplicationId").getOrElse("com.pocketlinux.terminal")
        minSdk = 24
        targetSdk = 36
        versionCode = flutter.versionCode
        versionName = flutter.versionName
    }

    val privateStore = System.getenv("POCKET_KEYSTORE")
    if (privateStore != null) {
        signingConfigs.create("localRelease") {
            storeFile = file(privateStore)
            storePassword = System.getenv("POCKET_PASSWORD")
            keyPassword = System.getenv("POCKET_KEY_PASSWORD") ?: System.getenv("POCKET_PASSWORD")
            keyAlias = System.getenv("POCKET_ALIAS") ?: "pocket"
        }
    }
    buildTypes {
        release {
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (privateStore != null) "localRelease" else "debug")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

flutter {
    source = "../.."
}

// Source-only checkout intentionally omits the locally supplied runtime.
// Keep this check at the Android preBuild boundary, not Flutter unit tests.
tasks.matching { it.name == "preBuild" }.configureEach {
    doFirst {
        val runtime = listOf(
            "assets/ubuntu-arm64.tgz", "assets/wechat-arm64", "assets/cacert.pem",
            "jniLibs/arm64-v8a/libpocket_proot.so", "jniLibs/arm64-v8a/libpocket_loader.so",
            "jniLibs/arm64-v8a/libpocket_pty.so"
        )
        val missing = runtime.filterNot { file("src/main/$it").isFile }
        check(missing.isEmpty()) {
            "Local runtime missing: ${missing.joinToString()}. See BUILD.md; do not publish these resources."
        }
    }
}
