package com.lumen.player.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val mediaId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlist_items", primaryKeys = ["playlistId", "mediaId"])
data class PlaylistItemEntity(
    val playlistId: Long,
    val mediaId: String,
    val sortOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_lyrics")
data class CachedLyricsEntity(
    @PrimaryKey val mediaId: String,
    val rawLrc: String,
    val translatedLrc: String?,
    val source: String,
    val offsetMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_metadata")
data class CachedMetadataEntity(
    @PrimaryKey val mediaId: String,
    val artworkUrl: String?,
    val albumName: String?,
    val releaseYear: String?,
    val genre: String?,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey val mediaId: String,
    val playedAt: Long = System.currentTimeMillis(),
    val playCount: Int = 1
)

@Entity(tableName = "custom_media_overrides")
data class CustomMediaOverrideEntity(
    @PrimaryKey val mediaId: String,
    val title: String,
    val artist: String,
    val album: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface FavoriteDao {
    @Query("SELECT mediaId FROM favorites ORDER BY addedAt DESC")
    fun observeFavoriteIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaId = :mediaId")
    suspend fun delete(mediaId: String)

    @Query("DELETE FROM favorites WHERE mediaId IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE mediaId = :mediaId)")
    suspend fun isFavorite(mediaId: String): Boolean
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_items ORDER BY sortOrder ASC, addedAt ASC")
    fun observeAllPlaylistItems(): Flow<List<PlaylistItemEntity>>

    @Insert
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun clearPlaylistItems(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addItemToPlaylist(item: PlaylistItemEntity)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaId = :mediaId")
    suspend fun removeItemFromPlaylist(playlistId: Long, mediaId: String)

    @Query("DELETE FROM playlist_items WHERE mediaId IN (:ids)")
    suspend fun removeMediaFromAllPlaylists(ids: List<String>)
}

@Dao
interface LyricsCacheDao {
    @Query("SELECT * FROM cached_lyrics WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getByMediaId(mediaId: String): CachedLyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedLyricsEntity)

    @Query("UPDATE cached_lyrics SET offsetMs = :offsetMs WHERE mediaId = :mediaId")
    suspend fun updateOffset(mediaId: String, offsetMs: Long)

    @Query("DELETE FROM cached_lyrics WHERE mediaId IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    /** 已有歌词缓存的媒体 ID 列表，供"资料健康度"统计使用。 */
    @Query("SELECT mediaId FROM cached_lyrics WHERE rawLrc != ''")
    fun observeCachedIds(): Flow<List<String>>

    @Query("DELETE FROM cached_lyrics")
    suspend fun clearAll()
}

@Dao
interface MetadataCacheDao {
    @Query("SELECT * FROM cached_metadata WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getByMediaId(mediaId: String): CachedMetadataEntity?

    @Query("SELECT * FROM cached_metadata")
    fun observeAll(): Flow<List<CachedMetadataEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedMetadataEntity)

    @Query("DELETE FROM cached_metadata WHERE mediaId IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM cached_metadata")
    suspend fun clearAll()
}

@Dao
interface PlayHistoryDao {
    @Query("SELECT * FROM play_history ORDER BY playedAt DESC LIMIT 50")
    fun observeRecent(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history ORDER BY playCount DESC, playedAt DESC LIMIT 30")
    fun observeMostPlayed(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history")
    fun observeAllHistory(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history WHERE mediaId = :mediaId LIMIT 1")
    suspend fun get(mediaId: String): PlayHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PlayHistoryEntity)

    @Query("DELETE FROM play_history WHERE mediaId IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}

@Dao
interface MediaOverrideDao {
    @Query("SELECT * FROM custom_media_overrides")
    fun observeAll(): Flow<List<CustomMediaOverrideEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomMediaOverrideEntity)

    @Query("DELETE FROM custom_media_overrides WHERE mediaId IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}

@Database(
    entities = [
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        CachedLyricsEntity::class,
        CachedMetadataEntity::class,
        PlayHistoryEntity::class,
        CustomMediaOverrideEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class LumenDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun lyricsCacheDao(): LyricsCacheDao
    abstract fun metadataCacheDao(): MetadataCacheDao
    abstract fun playHistoryDao(): PlayHistoryDao
    abstract fun mediaOverrideDao(): MediaOverrideDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `custom_media_overrides` (" +
                        "`mediaId` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`artist` TEXT NOT NULL, " +
                        "`album` TEXT NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`mediaId`)" +
                        ")"
                )
            }
        }

        fun build(context: Context): LumenDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                LumenDatabase::class.java,
                "lumen_player.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
