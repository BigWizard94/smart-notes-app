# Smart Notes R8 rules.

# Room: the generated *_Impl classes are looked up by reflection using the
# database class name, so keep the database class (and its generated impl).
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep @androidx.room.Database class *
-keep class com.smartnotes.NoteDatabase_Impl { *; }
-keep class com.smartnotes.NoteDao_Impl { *; }
-dontwarn androidx.room.**
