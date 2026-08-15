# Room and Hilt generate code that is only referenced reflectively in places.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @dagger.hilt.android.HiltAndroidApp class * { *; }

# Keep the domain model intact: entity/field names are used as Room column names and as
# stable signal codes persisted in the readings table.
-keep class com.astrolocal.core.model.** { *; }
-keep class com.astrolocal.core.data.db.** { *; }
