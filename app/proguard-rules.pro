-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# kotlinx.serialization (used for Navigation Compose type-safe routes & JSON)
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keepclassmembers class * extends kotlinx.serialization.internal.GeneratedSerializer {
    *;
}
-keep,includedescriptorclasses class com.hazemdev.hazemtakl.**$$serializer { *; }
-keepclassmembers class com.hazemdev.hazemtakl.** {
    *** Companion;
}
-keepclasseswithmembers class com.hazemdev.hazemtakl.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# WorkManager workers instantiated via reflection
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.hazemdev.hazemtakl.background.** { *; }

# Room database & entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep class com.hazemdev.hazemtakl.core.database.** { *; }

# Biometric & OkHttp platform optional references
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn sun.misc.Unsafe
-dontwarn javax.annotation.**
