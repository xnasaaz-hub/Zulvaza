# R8 / ProGuard rules for ZULVAZA Seller Center

-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod

# Keep app data models, remote payloads, and UI state classes
-keep class com.example.data.model.** { *; }
-keep class com.example.data.remote.** { *; }
-keep class org.json.** { *; }

# Keep OkHttp / Conscrypt / Coroutines optional annotations quiet
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_snuff.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn kotlinx.coroutines.**

# ML Kit (Text Recognition + Face Detection)
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# CameraX & Media3
-keepclassmembers class androidx.camera.** { *; }
-dontwarn androidx.camera.**
-dontwarn androidx.media3.**

# Firebase & Google Services (preserve auto-init providers and dynamic string lookups)
-keep class com.google.firebase.** { *; }
-keepclassmembers class * {
    @com.google.firebase.components.Component *;
}
-dontwarn com.google.firebase.**

# WorkManager & Messaging Service
-keep class * extends androidx.work.CoroutineWorker { *; }
-keep class com.example.service.** { *; }


