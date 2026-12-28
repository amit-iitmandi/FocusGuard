-keep class * extends androidx.room.RoomDatabase {
    void <init>();
}
-keep @androidx.room.Entity class *
-keep class com.focusguard.app.data.local.** { *; }
-keep class com.focusguard.app.service.** { *; }
