# Keep Room entities, DAOs, and generated database classes
-keep class com.deepwork.blocker.data.db.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep Android components referenced from manifest
-keep class com.deepwork.blocker.DeepWorkApplication { *; }
-keep class com.deepwork.blocker.MainActivity { *; }
-keep class com.deepwork.blocker.ui.override.UrgentOverrideActivity { *; }
-keep class com.deepwork.blocker.service.** { *; }
-keep class com.deepwork.blocker.receiver.** { *; }
