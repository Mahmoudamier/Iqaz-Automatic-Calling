# Keep Room generated implementations and annotations.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn org.jetbrains.annotations.**
