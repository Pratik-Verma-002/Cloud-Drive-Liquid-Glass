# Proguard rules for GLARRY
-keepattributes *Annotation*
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}
-dontwarn com.google.api.client.**
-dontwarn com.google.common.**
