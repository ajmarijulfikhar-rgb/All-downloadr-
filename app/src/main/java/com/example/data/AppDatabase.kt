package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads WHERE isTrashed = 0 AND isVaultLocked = 0 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM downloads WHERE status = 'QUEUED' AND isTrashed = 0 AND isVaultLocked = 0 ORDER BY queueOrder ASC, createdAt ASC")
    fun observeQueued(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM downloads WHERE status = 'ACTIVE' AND isTrashed = 0 AND isVaultLocked = 0 ORDER BY updatedAt DESC")
    fun observeActive(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM downloads WHERE status = 'COMPLETED' AND isTrashed = 0 AND isVaultLocked = 0 ORDER BY updatedAt DESC")
    fun observeCompleted(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM downloads WHERE status IN ('FAILED', 'CANCELLED') AND isTrashed = 0 AND isVaultLocked = 0 ORDER BY updatedAt DESC")
    fun observeFailed(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM downloads WHERE isTrashed = 1 ORDER BY updatedAt DESC")
    fun observeTrashed(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM downloads WHERE isVaultLocked = 1 AND isTrashed = 0 ORDER BY updatedAt DESC")
    fun observeVaultLocked(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadItemEntity?

    @Query("SELECT COALESCE(MAX(queueOrder), 0) FROM downloads WHERE status = 'QUEUED' AND isTrashed = 0")
    suspend fun getMaxQueueOrder(): Int

    @Query("SELECT * FROM downloads WHERE status = 'QUEUED' AND isTrashed = 0 ORDER BY queueOrder ASC, createdAt ASC LIMIT 1")
    suspend fun getNextQueued(): DownloadItemEntity?

    @Query("SELECT COUNT(*) FROM downloads WHERE status = 'ACTIVE' AND isTrashed = 0")
    suspend fun countActive(): Int

    @Query("SELECT COUNT(*) FROM downloads WHERE url = :url AND status IN ('QUEUED', 'ACTIVE') AND isTrashed = 0")
    suspend fun countPendingForUrl(url: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DownloadItemEntity): Long

    @Update
    suspend fun update(item: DownloadItemEntity)

    @Query(
        """
        UPDATE downloads
        SET downloadedBytes = :downloaded,
            totalBytes = :total,
            speedBytesPerSec = :speed,
            supportsRange = :supportsRange,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateProgress(
        id: Long,
        downloaded: Long,
        total: Long,
        speed: Long,
        supportsRange: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE downloads
        SET status = :status,
            speedBytesPerSec = 0,
            errorMessage = :errorMessage,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateStatus(
        id: Long,
        status: String,
        errorMessage: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET isTrashed = :trashed, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setTrashed(id: Long, trashed: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE downloads SET isVaultLocked = :locked, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setVaultLocked(id: Long, locked: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE downloads SET queueOrder = :newOrder, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateQueueOrder(id: Long, newOrder: Int, updatedAt: Long = System.currentTimeMillis())

    @Transaction
    suspend fun swapQueueOrder(firstId: Long, secondId: Long) {
        val first = getById(firstId) ?: return
        val second = getById(secondId) ?: return
        val firstOrder = first.queueOrder
        val secondOrder = second.queueOrder
        if (firstOrder == secondOrder) {
            updateQueueOrder(firstId, secondOrder + 1)
            updateQueueOrder(secondId, firstOrder)
        } else {
            updateQueueOrder(firstId, secondOrder)
            updateQueueOrder(secondId, firstOrder)
        }
    }

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM downloads WHERE isTrashed = 1")
    suspend fun emptyTrash()

    @Query("DELETE FROM downloads WHERE status = 'QUEUED' AND isTrashed = 0")
    suspend fun clearQueued()

    @Query("DELETE FROM downloads WHERE status IN ('COMPLETED', 'FAILED', 'CANCELLED') AND isTrashed = 0 AND isVaultLocked = 0")
    suspend fun clearHistory()

    @Query("DELETE FROM downloads")
    suspend fun clearAll()
}

@Dao
interface ErrorLogDao {
    @Query("SELECT * FROM error_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeRecent(): Flow<List<ErrorLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ErrorLogEntity)

    @Query("DELETE FROM error_logs")
    suspend fun clearAll()
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE isError = 0 ORDER BY timestamp ASC, id ASC")
    suspend fun getConversationHistory(): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Database(
    entities = [DownloadItemEntity::class, ErrorLogEntity::class, ChatMessageEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun errorLogDao(): ErrorLogDao
    abstract fun chatMessageDao(): ChatMessageDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ajmeri_downloader.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
