# ProGuard / R8 rules for Cloud Drive (Liquid Glass)

# Preserve generic signatures and annotations used by Room, Gson & Google API Client
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod, AnnotationDefault, Exceptions

# Room database & entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}
-keep @androidx.room.Entity class * { *; }

# Google API Client + Google Drive API v3 + Gson reflection (@Key)
-keepclassmembers class * {
    @com.google.api.client.util.Key <fields>;
}
-keep class com.google.api.services.drive.model.** { *; }
-keep class com.google.api.client.googleapis.** { *; }
-keep class com.google.api.client.json.** { *; }
-keep class com.google.api.client.http.** { *; }
-keep class com.google.api.client.util.** { *; }
-keep class com.google.gson.** { *; }
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# WorkManager workers instantiated reflectively
-keep class com.glarry.filemanager.data.transfer.TransferWorker { *; }
-keep class com.glarry.filemanager.data.drive.DriveSyncWorker { *; }
-keep class com.glarry.filemanager.data.local.TrashCleanupWorker { *; }
-keep class com.glarry.filemanager.data.backup.PhoneBackupWorker { *; }
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Suppress benign warnings from optional transitive annotations/APIs in Google HTTP/API jars
-dontwarn com.google.api.client.**
-dontwarn com.google.common.**
-dontwarn org.apache.commons.**
-dontwarn org.apache.http.**
-dontwarn java.lang.management.**
-dontwarn javax.annotation.**
-dontwarn javax.naming.**
-dontwarn javax.xml.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.checkerframework.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn com.google.j2objc.annotations.**
-dontwarn sun.misc.Unsafe
-dontwarn kotlin.annotations.jvm.**
-dontwarn org.jetbrains.annotations.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
