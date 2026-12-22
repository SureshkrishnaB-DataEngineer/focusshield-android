# FocusShield ProGuard / R8 rules
# Room, Jetpack Compose, and AndroidX libraries bundle their own consumer rules.

# Preserve enum values serialized by name in SharedPreferences and offline JSON backups
-keepclassmembers enum io.github.sureshkrishnab.focusshield.models.AppThemeMode {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    <fields>;
}

-keepclassmembers enum io.github.sureshkrishnab.focusshield.blocking.AlarmReason {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    <fields>;
}

# Preserve Room entities and database class metadata
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers @androidx.room.Entity class * {
    <fields>;
    <init>(...);
}
