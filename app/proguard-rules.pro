# ==========================================
# FeiWen R8 / ProGuard Hardening & Keep Rules
# ==========================================

-optimizationpasses 3
-repackageclasses 'fw'
-allowaccessmodification
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Strip verbose debug logs in Release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Media3 & Jellyfin FFmpeg JNI native methods
-keep class org.jellyfin.media3.** { *; }
-keep class androidx.media3.** { *; }
-keepclasseswithmembers class * {
    native <methods>;
}

# Room Database & Entities / DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class com.lumen.player.data.local.*_Impl { *; }

# Kotlinx Serialization
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.lumen.player.**$$serializer { *; }
-keepclassmembers class com.lumen.player.** {
    *** Companion;
}

# Pure-Java LAME MP3 encoder
-keep class de.sciss.jump3r.** { *; }
-dontwarn javax.sound.sampled.**

# QuickJS Kotlin / CashApp & HostBridge interface (prevent R8 class merging!)
-keep class app.cash.quickjs.** { *; }
-keep interface com.lumen.player.plugin.QuickJsPluginEngine$HostBridge { *; }
-keepclassmembers class * implements com.lumen.player.plugin.QuickJsPluginEngine$HostBridge { *; }

# OkHttp / Okio / Conscrypt optional platform refs
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn coil.**
