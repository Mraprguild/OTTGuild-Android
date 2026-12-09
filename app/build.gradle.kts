plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
// Firebase config is optional: apply its plugin only when the file is present
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}
android {
    namespace = "online.ottguild.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "online.ottguild.app"
        minSdk = 24
        targetSdk = 36
        // Offset keeps release numbers above the earlier test builds
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt()?.plus(100) ?: 22
        versionName = "2.11"
    }
    // Optional permanent key from environment variables; without it the debug key is used
    val keystorePath = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        if (keystorePath != null) {
            create("permanent") {
                storeFile = file(keystorePath)
                storeType = "PKCS12"
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = "ottguild"
                keyPassword = System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName(
                if (keystorePath != null) "permanent" else "debug")
            // Shrinks and obfuscates the app's own code; harder to reverse-engineer
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    defaultConfig {
        manifestPlaceholders["selfUpdate"] = (System.getenv("KEYSTORE_FILE") != null).toString()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.8.0")
    implementation("androidx.media3:media3-exoplayer-dash:1.8.0")
    implementation("androidx.media3:media3-ui:1.8.0")
    implementation("com.onesignal:OneSignal:[5.11.0, 5.99.99]")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
}
