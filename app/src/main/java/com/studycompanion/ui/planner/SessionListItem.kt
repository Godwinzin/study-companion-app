package com.studycompanion.ui.planner

import com.studycompanion.data.local.entities.SessionWithSubject
import java.time.LocalDate

sealed interface SessionListItem {
    data class Header(val date: LocalDate) : SessionListItem
    data class Row(val data: SessionWithSubject) : SessionListItem
}