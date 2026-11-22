package com.studycompanion.ui.notifications

import android.os.Bundle
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import com.studycompanion.R
import com.studycompanion.databinding.FragmentNotificationsBinding
import com.studycompanion.ui.common.Dialogs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** The inbox behind the bell on Home: reminders and timer alerts the app has sent. */
@AndroidEntryPoint
class NotificationsFragment : Fragment(R.layout.fragment_notifications) {

    private var _binding: FragmentNotificationsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: NotificationsViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNotificationsBinding.bind(view)

        // The bottom bar is hidden here, so keep the list above the navigation bar.
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(bottom = bars.bottom)
            insets
        }

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_mark_all_read -> { viewModel.markAllRead(); true }
                R.id.action_clear_all -> {
                    Dialogs.showConfirmDelete(
                        context = requireContext(),
                        title = getString(R.string.notifications_clear_all),
                        message = getString(R.string.notifications_clear_message)
                    ) { viewModel.clear() }
                    true
                }
                else -> false
            }
        }

        val adapter = NotificationAdapter { item -> if (!item.isRead) viewModel.markRead(item) }
        binding.recycler.adapter = adapter

        // Swipe left or right to remove one notification; a red "Delete" background shows while swiping.
        ItemTouchHelper(SwipeToDelete(requireContext()) { position ->
            viewModel.delete(adapter.itemAt(position))
        }).attachToRecyclerView(binding.recycler)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.items.collect { list ->
                    if (list == null) return@collect
                    binding.emptyState.isVisible = list.isEmpty()
                    binding.recycler.isVisible = list.isNotEmpty()
                    binding.toolbar.menu.findItem(R.id.action_mark_all_read)?.isEnabled = list.any { !it.isRead }
                    binding.toolbar.menu.findItem(R.id.action_clear_all)?.isEnabled = list.isNotEmpty()
                    adapter.submitList(list)
                }
            }
        }
    }

    override fun onDestroyView() {
        binding.recycler.adapter = null
        super.onDestroyView()
        _binding = null
    }
}
