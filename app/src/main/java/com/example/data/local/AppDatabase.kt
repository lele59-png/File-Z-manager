package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_folders")
data class SavedFolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val lastOpenedAt: Long
)

@Entity(tableName = "push_history")
data class PushHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val repoFullName: String,
    val repoUrl: String,
    val branch: String,
    val commitSha: String,
    val commitMessage: String,
    val isNewRepo: Boolean,
    val isPrivate: Boolean,
    val fileCount: Int,
    val totalBytes: Long,
    val skippedCount: Int,
    val sourceFolderName: String,
    val status: String, // "SUCCESS" or "FAILED"
    val errorMessage: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "push_file_logs",
    foreignKeys = [
        ForeignKey(
            entity = PushHistoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["historyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("historyId")]
)
data class PushFileLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val historyId: Long,
    val relativePath: String,
    val sizeBytes: Long,
    val blobSha: String = "",
    val status: String, // "SUCCESS", "SKIPPED", "FAILED"
    val detailMessage: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface FileZDao {

    @Query("SELECT * FROM saved_folders ORDER BY lastOpenedAt DESC")
    fun observeSavedFolders(): Flow<List<SavedFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: SavedFolderEntity)

    @Query("DELETE FROM saved_folders WHERE treeUri = :treeUri")
    suspend fun removeFolder(treeUri: String)

    @Query("SELECT * FROM push_history ORDER BY timestamp DESC")
    fun observePushHistory(): Flow<List<PushHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPushHistory(entry: PushHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPushFileLogs(logs: List<PushFileLogEntity>)

    @Query("SELECT * FROM push_file_logs WHERE historyId = :historyId ORDER BY id ASC")
    fun observeFileLogsForHistory(historyId: Long): Flow<List<PushFileLogEntity>>

    @Query("SELECT * FROM push_file_logs WHERE historyId = :historyId ORDER BY id ASC")
    suspend fun getFileLogsForHistory(historyId: Long): List<PushFileLogEntity>

    @Query("DELETE FROM push_history WHERE id = :id")
    suspend fun deletePushHistory(id: Long)

    @Query("DELETE FROM push_history")
    suspend fun clearPushHistory()
}

@Database(
    entities = [SavedFolderEntity::class, PushHistoryEntity::class, PushFileLogEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): FileZDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "file_z_manager.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
