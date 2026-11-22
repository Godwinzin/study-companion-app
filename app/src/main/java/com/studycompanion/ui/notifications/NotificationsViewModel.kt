package com.studycompanion.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.AppNotificationEntity
import com.studycompanion.data.repository.NotificationInboxRepository
import com.studycompanion.notifications.NotificationHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repository: NotificationInboxRepository,
    private val notifications: NotificationHelper
) : ViewModel() {

    /** null means "still loading". */
    val items: StateFlow<List<AppNotificationEntity>?> = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Marks one read and removes it from the phone's notification bar too. */
    fun markRead(item: AppNotificationEntity) {
        notifications.dismiss(item.systemId)
        viewModelScope.launch { repository.markRead(item.id) }
    }

    fun markAllRead() {
        notifications.dismissAll()
        viewModelScope.launch { repository.markAllRead() }
    }

    fun delete(item: AppNotificationEntity) {
        notifications.dismiss(item.systemId)
        viewModelScope.launch { repository.delete(item.id) }
    }

    fun clear() {
        notifications.dismissAll()
        viewModelScope.launch { repository.clear() }
    }
}
