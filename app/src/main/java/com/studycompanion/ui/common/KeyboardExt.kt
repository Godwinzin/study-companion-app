package com.studycompanion.ui.common

import android.view.View
import android.view.inputmethod.InputMethodManager

/** Hides the on-screen keyboard. */
fun View.hideKeyboard() {
    context.getSystemService(InputMethodManager::class.java)
        ?.hideSoftInputFromWindow(windowToken, 0)
}