package com.studycompanion.ui.learn

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.google.android.material.tabs.TabLayoutMediator
import com.studycompanion.R
import com.studycompanion.databinding.FragmentLearnHostBinding
import com.studycompanion.ui.notes.NotesFragment
import com.studycompanion.ui.flashcards.FlashcardsFragment
import com.studycompanion.ui.quiz.QuizzesFragment
import com.studycompanion.ui.reading.ReadingFragment
import com.studycompanion.ui.documents.DocumentsFragment

/** Hosts the five Learn tabs: Subjects, Reading, Notes, Cards and Quizzes. */
class LearnHostFragment : Fragment(R.layout.fragment_learn_host) {

    private var _binding: FragmentLearnHostBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentLearnHostBinding.bind(view)

        binding.pager.adapter = object : FragmentStateAdapter(childFragmentManager, viewLifecycleOwner.lifecycle) {
            override fun getItemCount(): Int = 6
            override fun createFragment(position: Int): Fragment = when (position) {
                0 -> LearnFragment()
                1 -> ReadingFragment()
                2 -> NotesFragment()
                3 -> FlashcardsFragment()
                4 -> QuizzesFragment()
                else -> DocumentsFragment()
            }
        }

        TabLayoutMediator(binding.tabLayout, binding.pager) { tab, position ->
            tab.setText(
                when (position) {
                    0 -> R.string.tab_learn_subjects
                    1 -> R.string.tab_reading
                    2 -> R.string.tab_notes
                    3 -> R.string.tab_cards
                    4 -> R.string.tab_quizzes
                    else -> R.string.tab_documents
                }
            )
        }.attach()
    }

    override fun onDestroyView() {
        binding.pager.adapter = null
        super.onDestroyView()
        _binding = null
    }
}
