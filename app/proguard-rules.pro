# Shared R8 rules (debug and release). The libraries in use ship their own consumer rules
# (Compose, Room, Media3, Coil, coroutines); these are only the app-specific additions.

# Readable stack traces: the in-app crash reporter (filesDir/last_crash.txt) copies them verbatim.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room opens AppDatabase_Impl by name (Class.forName) — R8 cannot see that reference.
-keep class com.offlinemusic.player.data.db.AppDatabase_Impl { *; }
# Entities are instantiated by generated code and the DAO is implemented by a generated class.
-keep class com.offlinemusic.player.data.db.PlaylistEntity { *; }
-keep class com.offlinemusic.player.data.db.PlaylistSongCrossRef { *; }
-keep class com.offlinemusic.player.data.db.LyricsEntity { *; }
-keep class com.offlinemusic.player.data.db.PlaylistDao { *; }
-keep class com.offlinemusic.player.data.db.LyricsDao { *; }

# The service is started by class from the manifest / PlayerManager; keep its name stable so
# `adb` / logcat / the smoke test can address it.
-keep class com.offlinemusic.player.playback.PlaybackService { *; }

# android.util.LruCache / org.json are platform classes — nothing to keep. Coil's singleton
# ImageLoader is created reflectively by Coil itself (its consumer rules cover it).
