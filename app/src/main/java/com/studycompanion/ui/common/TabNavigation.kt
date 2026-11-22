package com.studycompanion.ui.common

import androidx.annotation.IdRes
import androidx.fragment.app.Fragment
import com.studycompanion.MainActivity

/** Switches bottom tab the same way tapping it does, so each tab keeps its own history. */
fun Fragment.switchTab(@IdRes destinationId: Int) {
    (requireActivity() as MainActivity).selectTab(destinationId)
}