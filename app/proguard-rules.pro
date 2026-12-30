-keep class * extends androidx.room.RoomDatabase {
    void <init>();
}
-keep @androidx.room.Entity class *
-keep class com.focusguard.app.data.local.** { *; }
-keep class com.focusguard.app.service.** { *; }
-keep class com.focusguard.app.data.backup.** { *; }
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.focusguard.app.data.backup.**$$serializer { *; }
-keepclassmembers class com.focusguard.app.data.backup.** { *** Companion; }
-keepclasseswithmembers class com.focusguard.app.data.backup.** { kotlinx.serialization.KSerializer serializer(...); }
