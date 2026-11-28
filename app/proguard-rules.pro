# R8 / ProGuard rules for ZULVAZA Seller Center

-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod

# Keep app data models and UI state classes
-keep class com.example.data.model.** { *; }
-keep class com.example.data.remote.GitHubReleaseInfo { *; }
-keep class com.example.data.remote.ReleaseApkAssetCandidate { *; }
-keep class com.example.data.remote.SelectedReleaseApk { *; }

# Keep OkHttp / Conscrypt optional annotations quiet
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_snuff.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ML Kit (Text Recognition + Face Detection)
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# CameraX & Media3
-keepclassmembers class androidx.camera.** { *; }
-dontwarn androidx.camera.**
-dontwarn androidx.media3.**
