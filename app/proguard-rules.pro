# SeekerPulse Release R8 / ProGuard Rules

# Preserve Android AppWidgetProvider and WorkManager CoroutineWorker classes instantiated by reflection
-keep class com.seekerpulse.widget.SeekerPulseWidgetProvider { *; }
-keep class com.seekerpulse.alerts.PriceAlertWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Preserve Solana Mobile Seeker Connect & MWA clientlib classes
-keep class com.solanamobile.** { *; }
-dontwarn com.solanamobile.**

# Preserve Base58 / multimult encoder classes
-keep class com.funkatronics.** { *; }
-dontwarn com.funkatronics.**

# Preserve CameraX & ZXing core
-keep class androidx.camera.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# Preserve Kotlin coroutines & WorkManager reflection hooks
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keepattributes SourceFile,LineNumberTable
