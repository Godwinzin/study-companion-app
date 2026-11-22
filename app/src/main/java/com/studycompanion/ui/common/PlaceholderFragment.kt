package com.studycompanion.ui.common

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.studycompanion.R

/** Temporary screen used by tabs that are built in later phases. */
abstract class PlaceholderFragment(
    @StringRes private val titleRes: Int,
    @StringRes private val messageRes: Int
) : Fragment(R.layout.fragment_placeholder) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<TextView>(R.id.placeholderTitle).setText(titleRes)
        view.findViewById<TextView>(R.id.placeholderMessage).setText(messageRes)
    }
}