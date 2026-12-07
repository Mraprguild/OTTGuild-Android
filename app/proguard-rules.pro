# OneSignal keeps its own consumer rules; these cover the rest of the app.

# WebView JavaScript interfaces (none registered today, but safe if added later)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Media3 ExoPlayer: keep names used via reflection for extractors/renderers
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Kotlin coroutines on Android
-dontwarn kotlinx.coroutines.**

# Keep line numbers in stack traces for crash reports, hide the source file name
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
