# R8 / ProGuard rules for ZULVAZA Seller Center

-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations

# Keep Application, MainActivity, and ViewModels (instantiated via reflection)
-keep class com.zulvaza.sellercenter.ZulvazaApplication { *; }
-keep class com.zulvaza.sellercenter.MainActivity { *; }
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application);
}

# Keep AndroidX Startup Initializers (instantiated via reflection by InitializationProvider)
-keep class * extends androidx.startup.Initializer {
    <init>();
    public java.lang.Object create(android.content.Context);
    public java.util.List dependencies();
}
-keep class androidx.startup.InitializationProvider { *; }
-keep class androidx.work.WorkManagerInitializer { *; }
-keep class androidx.work.** { *; }
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.CoroutineWorker { *; }

# Keep app data models, remote payloads, workers, and services
-keep class com.zulvaza.sellercenter.data.model.** { *; }
-keep class com.zulvaza.sellercenter.data.remote.** { *; }
-keep class com.zulvaza.sellercenter.service.** { *; }
-keep class com.zulvaza.sellercenter.worker.** { *; }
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

# Firebase, Messaging, AI Logic & Google Services
-keep class com.google.firebase.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keepclassmembers class * {
    @com.google.firebase.components.Component *;
}
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
