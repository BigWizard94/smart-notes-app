# Smart Notes R8 rules.

# JNI: the native symbol is Java_com_smartnotes_WhisperEngine_transcribeOffline,
# so the class and native method names must survive obfuscation.
-keep class com.smartnotes.WhisperEngine {
    native <methods>;
}
-keepclasseswithmembernames class * {
    native <methods>;
}

# Room: the generated *_Impl classes are looked up by reflection using the
# database class name, so keep the database class (and its generated impl).
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep @androidx.room.Database class *
-keep class com.smartnotes.NoteDatabase_Impl { *; }
-keep class com.smartnotes.NoteDao_Impl { *; }
-dontwarn androidx.room.**
