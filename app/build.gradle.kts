import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.amurcanov.tgwsproxy"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.m0xvi.tgwsproxy.axy"
        targetSdk = 35
        val resolvedVersionCode = (project.findProperty("appVersionCode")?.toString()?.toIntOrNull())
            ?: System.getenv("APP_VERSION_CODE")?.toIntOrNull()
            ?: 217
        val resolvedVersionName = (project.findProperty("appVersionName")?.toString()?.trim()?.removePrefix("v"))
            ?: System.getenv("APP_VERSION_NAME")?.trim()?.removePrefix("v")
            ?: "2.0.17"
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    flavorDimensions.add("arch")
    productFlavors {
        create("arm32") {
            dimension = "arch"
            minSdk = 21
            ndk {
                abiFilters.clear()
                abiFilters.add("armeabi-v7a")
            }
        }
        create("arm64") {
            dimension = "arch"
            minSdk = 24
            ndk {
                abiFilters.clear()
                abiFilters.add("arm64-v8a")
            }
        }
        create("universal") {
            dimension = "arch"
            minSdk = 21
            ndk {
                abiFilters.clear()
                abiFilters.addAll(listOf("arm64-v8a", "armeabi-v7a"))
            }
        }
    }

    val localProperties = Properties()
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localProperties.load(localPropertiesFile.inputStream())
    }

    val configuredKeystorePath = System.getenv("ANDROID_KEYSTORE_FILE")
        ?.takeIf { it.isNotBlank() }
        ?: localProperties.getProperty("KEYSTORE_FILE")
    val resolvedKeystoreFile = configuredKeystorePath?.let { keyFile ->
        // Резолвим путь: если начинается с "..", берём от корня проекта.
        if (keyFile.startsWith("..")) file(rootDir.resolve(keyFile.substring(3))) else file(keyFile)
    }
    val signingStorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
        ?: localProperties.getProperty("KEYSTORE_PASSWORD")
    val signingKeyAlias = System.getenv("ANDROID_KEY_ALIAS")
        ?: localProperties.getProperty("KEY_ALIAS")
    val signingKeyPassword = System.getenv("ANDROID_KEY_PASSWORD")
        ?: localProperties.getProperty("KEY_PASSWORD")

    signingConfigs {
        create("release") {
            if (resolvedKeystoreFile != null) {
                if (resolvedKeystoreFile.exists()) {
                    storeFile = resolvedKeystoreFile
                    storePassword = signingStorePassword
                    keyAlias = signingKeyAlias
                    keyPassword = signingKeyPassword
                } else {
                    println("WARNING: Keystore file not found: ${resolvedKeystoreFile.absolutePath}")
                }
            }
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (resolvedKeystoreFile != null && resolvedKeystoreFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
                println("✅ Signing config applied: ${resolvedKeystoreFile.absolutePath}")
            } else if (System.getenv("REQUIRE_ANDROID_SIGNING") == "true") {
                error("Stable Android signing keystore is required for release builds; configure the GitHub Actions signing secrets.")
            } else {
                signingConfig = signingConfigs.getByName("debug")
                println("⚠️ WARNING: Keystore not found; using debug signing for this non-release build")
                println("   Looked for: ${resolvedKeystoreFile?.absolutePath ?: configuredKeystorePath}")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // composeOptions removed — AGP 9.x handles Compose compiler internally
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    sourceSets {
        getByName("main") {
            jniLibs.srcDirs("src/main/jniLibs")
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    // DataStore for persistent settings
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // JNA for easy C-shared library calls
    implementation("net.java.dev.jna:jna:5.14.0@aar")
    debugImplementation("com.squareup.leakcanary:leakcanary-android:2.14")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.appcompat:appcompat:1.6.1")
}
