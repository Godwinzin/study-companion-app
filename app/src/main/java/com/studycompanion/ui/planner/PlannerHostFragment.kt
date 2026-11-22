package com.studycompanion.ui.planner

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.google.android.material.tabs.TabLayoutMediator
import com.studycompanion.R
import com.studycompanion.databinding.FragmentPlannerHostBinding
import com.studycompanion.ui.common.PlannerFocus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.studycompanion.ui.countdown.CountdownsFragment

/** Hosts the four Planner tabs: Sessions, Assessments, Reminders and Countdowns. */
@AndroidEntryPoint
class PlannerHostFragment : Fragment(R.layout.fragment_planner_host) {

    @Inject lateinit var plannerFocus: PlannerFocus

    private var _binding: FragmentPlannerHostBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlannerHostBinding.bind(view)

        binding.pager.adapter = object : FragmentStateAdapter(childFragmentManager, viewLifecycleOwner.lifecycle) {
            override fun getItemCount(): Int = 4
            override fun createFragment(position: Int): Fragment = when (position) {
                0 -> SessionsFragment()
                1 -> AssessmentsFragment()
                2 -> PlannerFragment() // PlannerFragment = Reminders
                else -> CountdownsFragment()
            }
        }

        TabLayoutMediator(binding.tabLayout, binding.pager) { tab, position ->
            tab.setText(
                when (position) {
                    0 -> R.string.tab_sessions
                    1 -> R.string.tab_cats
                    2 -> R.string.tab_reminders
                    else -> R.string.tab_countdowns
                }
            )
        }.attach()

        // A tap on a Home card asks for the Assessments tab. Handle it whether this screen was just
        // created or is already open, so the card always lands on Assessments.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    plannerFocus.assessmentId.collect { id ->
                        if (id != null && _binding != null) binding.pager.setCurrentItem(1, false)
                    }
                }

                // Home asks for a particular tab (the Countdowns shortcut).
                launch {
                    plannerFocus.tab.collect { index ->
                        if (index != null && _binding != null) {
                            binding.pager.setCurrentItem(index.coerceIn(0, 3), false)
                            plannerFocus.consumeTab()
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val TAB_COUNTDOWNS = 3
    }

    override fun onDestroyView() {
        binding.pager.adapter = null
        super.onDestroyView()
        _binding = null
    }
}
