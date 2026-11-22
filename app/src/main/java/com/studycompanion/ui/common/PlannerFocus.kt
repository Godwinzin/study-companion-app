package com.studycompanion.ui.common

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Carries "open the CATs tab and highlight this CAT" from Home to the Planner. */
@Singleton
class PlannerFocus @Inject constructor() {
    private val _assessmentId = MutableStateFlow<Long?>(null)
    val assessmentId: StateFlow<Long?> = _assessmentId

    private val _tab = MutableStateFlow<Int?>(null)
    /** A Planner tab to open (see PlannerHostFragment.TAB_*), or null. */
    val tab: StateFlow<Int?> = _tab

    fun requestTab(index: Int) { _tab.value = index }
    fun consumeTab() { _tab.value = null }

    fun request(id: Long) { _assessmentId.value = id }
    fun consume() { _assessmentId.value = null }
}