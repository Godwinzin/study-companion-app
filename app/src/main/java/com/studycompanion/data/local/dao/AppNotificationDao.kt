package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.studycompanion.data.local.entities.AppNotificationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppNotificationDao {

    @Query("SELECT * FROM app_notifications ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AppNotificationEntity>>

    @Query("SELECT COUNT(*) FROM app_notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert
    suspend fun insert(item: AppNotificationEntity): Long

    /** Keeps the inbox from growing forever: only the newest 100 stay. */
    @Query(
        "DELETE FROM app_notifications WHERE id NOT IN (SELECT id FROM app_notifications ORDER BY createdAt DESC LIMIT 100)"
    )
    suspend fun trim()

    @Query("UPDATE app_notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: Long)

    /** Marks read every inbox entry that came from the given status-bar notification. */
    @Query("UPDATE app_notifications SET isRead = 1 WHERE systemId = :systemId AND systemId != 0")
    suspend fun markReadBySystemId(systemId: Int)

    /** How many live study sessions use this reminder; tells a session reminder from a plain one. */
    @Query("SELECT COUNT(*) FROM study_sessions WHERE reminderId = :reminderId AND isDeleted = 0")
    suspend fun sessionCountForReminder(reminderId: Long): Int

    @Query("UPDATE app_notifications SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM app_notifications WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM app_notifications")
    suspend fun clear()
}
