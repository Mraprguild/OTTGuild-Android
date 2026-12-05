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
        versionName = "2.5"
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
        }
    }
    defaultConfig {
        manifestPlaceholders["selfUpdate"] = (System.getenv("KEYSTORE_FILE") != null).toString()
    }
    // Real ads only in published releases; every other build shows Google's test banner
    defaultConfig {
        resValue("string", "banner_ad_unit",
            if (System.getenv("ADMOB_LIVE") == "true") "ca-app-pub-2342667287995482/9518783745"
            else "ca-app-pub-3940256099942544/9214589741")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation("com.google.android.gms:play-services-ads:24.5.0")
    implementation("com.google.android.ump:user-messaging-platform:3.2.0")
    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.8.0")
    implementation("androidx.media3:media3-exoplayer-dash:1.8.0")
    implementation("androidx.media3:media3-ui:1.8.0")
    implementation("com.onesignal:OneSignal:[5.11.0, 5.99.99]")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
}
