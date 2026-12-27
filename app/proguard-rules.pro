# TG Drive release rules.
# TDLib JNI bindings: native code calls these by name.
-keep class org.drinkless.tdlib.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# 0.9.8 startup-crash hardening: entry points Android/WorkManager instantiate
# by name must survive R8 in release.
-keep class com.rafi.teledrivenext.TgDriveApplication { *; }
-keep class com.rafi.teledrivenext.MainActivity { *; }
-keep class com.rafi.teledrivenext.drive.UploadService { *; }
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class * extends androidx.work.Worker { <init>(android.content.Context, androidx.work.WorkerParameters); }

# 1.0.5 hardening: strip android.util.Log calls from release.
-assumenosideeffects class android.util.Log {
    public static *** v(...);
    public static *** d(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
}
