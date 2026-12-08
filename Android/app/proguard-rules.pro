# [Diubah oleh Gemini - 2026-12-08] Aturan ProGuard/R8 untuk Stay Pro Android Signed Release APK
# Pertahankan model kotlinx.serialization (JSON Google Drive appDataFolder 1:1 Windows)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.staypro.android.engine.**$$serializer { *; }
-keepclassmembers class com.staypro.android.engine.** {
    *** Companion;
}
-keepclasseswithmembers class com.staypro.android.engine.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.staypro.android.data.**$$serializer { *; }
-keepclassmembers class com.staypro.android.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.staypro.android.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Pertahankan service, activity, & worker yang direferensikan di AndroidManifest / WorkManager
-keep class com.staypro.android.StayProApp { *; }
-keep class com.staypro.android.MainActivity { *; }
-keep class com.staypro.android.service.** { *; }
-keep class com.staypro.android.data.SyncWorker { *; }

# Pertahankan WorkManager, RoomDatabase (WorkDatabase_Impl), & App Startup Initializer dari R8 full-mode AGP 9
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.startup.Initializer {
    public <init>();
}
