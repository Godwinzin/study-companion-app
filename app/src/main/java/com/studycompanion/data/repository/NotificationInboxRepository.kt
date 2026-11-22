package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.AppNotificationDao
import com.studycompanion.data.local.entities.AppNotificationEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class NotificationInboxRepository @Inject constructor(private val dao: AppNotificationDao) {

    fun observeAll(): Flow<List<AppNotificationEntity>> = dao.observeAll()
    fun observeUnreadCount(): Flow<Int> = dao.observeUnreadCount()

    suspend fun markRead(id: Long) = dao.markRead(id)
    suspend fun markReadBySystemId(systemId: Int) = dao.markReadBySystemId(systemId)
    suspend fun markAllRead() = dao.markAllRead()
    suspend fun delete(id: Long) = dao.delete(id)
    suspend fun clear() = dao.clear()
}
