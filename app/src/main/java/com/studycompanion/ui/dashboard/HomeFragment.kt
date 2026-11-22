package com.studycompanion.ui.dashboard

import android.content.res.ColorStateList
import android.graphics.Rect
import androidx.core.os.bundleOf
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.studycompanion.R
import com.studycompanion.data.preferences.UserPreferences
import com.studycompanion.databinding.FragmentHomeBinding
import com.studycompanion.ui.common.CountdownFormat
import com.studycompanion.ui.common.PlannerFocus
import com.studycompanion.ui.planner.PlannerHostFragment
import com.studycompanion.ui.common.switchTab
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: HomeViewModel by viewModels()

    @Inject lateinit var plannerFocus: PlannerFocus

    private var userName = UserPreferences.DEFAULT_NAME

    /** The carousel position, kept here because the view is rebuilt when Home is revisited. */
    private var carouselPosition = -1

    /** Cards that can be studied now, so the Flashcards card knows where to send you. */
    private var cardsAvailable = 0

    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val dayTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.getDefault())

    private val catAdapter = HomeAssessmentAdapter { item ->
        plannerFocus.request(item.id)
        switchTab(R.id.plannerFragment)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentHomeBinding.bind(view)

        binding.dateText.text = LocalDate.now()
            .format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))

        binding.bellButton.setOnClickListener {
            findNavController().navigate(R.id.notificationsFragment)
        }
        binding.settingsButton.setOnClickListener {
            findNavController().navigate(R.id.settingsFragment)
        }
        binding.subjectsButton.setOnClickListener {
            switchTab(R.id.learnFragment)
        }
        binding.aiButton.setOnClickListener {
            Toast.makeText(requireContext(), R.string.coming_soon, Toast.LENGTH_SHORT).show()
        }
        binding.readingCard.setOnClickListener { switchTab(R.id.learnFragment) }
        binding.flashcardCard.setOnClickListener {
            if (cardsAvailable > 0) {
                findNavController().navigate(R.id.flashcardReviewFragment, bundleOf("subjectId" to 0L))
            } else {
                switchTab(R.id.learnFragment)
            }
        }

        binding.countdownCard.setOnClickListener {
            plannerFocus.requestTab(PlannerHostFragment.TAB_COUNTDOWNS)
            switchTab(R.id.plannerFragment)
        }

        setUpCarousel()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.userName.collect { name ->
                        userName = name
                        updateGreeting()
                    }
                }
                launch {
                    viewModel.uiState.collect { state -> state?.let(::bindState) }
                }
                launch { autoAdvanceCats() }
            }
        }
    }

    private fun setUpCarousel() {
        val pager = binding.catPager
        pager.adapter = catAdapter
        pager.offscreenPageLimit = 1

        // Each card fills the width of the other Home cards. The section reaches the screen edges,
        // so a card slides in from the edge of the screen while swiping. At rest only one shows.
        val inner = pager.getChildAt(0) as RecyclerView
        inner.clipToPadding = false
        inner.setPadding(dp(8), 0, dp(8), 0)
        // The gap is an item decoration rather than a page transformer: a decoration has no state
        // that can be left over after the cards are recycled, so the cards cannot end up offset.
        inner.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
                outRect.left = dp(8)
                outRect.right = dp(8)
            }
        })

        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                carouselPosition = position
                updateCarouselIndicators(position)
            }
        })

        // Coming back to Home builds a new pager around the old adapter, so put the dots and the
        // position back. Posted so it runs after Android has restored the view state.
        if (catAdapter.realCount > 0) {
            rebuildDots()
            pager.post {
                if (_binding == null) return@post
                val target = if (carouselPosition in 0 until catAdapter.itemCount) {
                    carouselPosition
                } else {
                    catAdapter.startPosition()
                }
                pager.setCurrentItem(target, false)
                updateCarouselIndicators(pager.currentItem)
            }
        }

        binding.catPrev.setOnClickListener { pager.setCurrentItem(pager.currentItem - 1, true) }
        binding.catNext.setOnClickListener { pager.setCurrentItem(pager.currentItem + 1, true) }
    }

    /** Moves the carousel along every few seconds while Home is on screen. */
    private suspend fun autoAdvanceCats() {
        while (true) {
            delay(4_500)
            val count = catAdapter.realCount
            val pager = _binding?.catPager ?: return
            if (count > 1 && pager.scrollState == ViewPager2.SCROLL_STATE_IDLE) {
                pager.setCurrentItem(pager.currentItem + 1, true)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // If the screen turned off in the middle of a slide, settle on a whole card.
        _binding?.catPager?.let { pager ->
            if (pager.scrollState != ViewPager2.SCROLL_STATE_IDLE) pager.setCurrentItem(pager.currentItem, false)
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            updateGreeting()
            catAdapter.refresh()
            updateCarouselIndicators(binding.catPager.currentItem)
        }
    }

    private fun bindState(state: HomeUiState) {
        binding.goalValueText.text = emphasizeFirstWord(
            text = getString(R.string.home_goal_value_format, state.completedMinutes, state.goalMinutes),
            bigSp = 40,
            smallSp = 18,
            restColor = 0xCCFFFFFF.toInt()
        )
        binding.goalTargetText.text = if (state.goalMinutes % 60 == 0) {
            getString(R.string.home_goal_target_hours, state.goalMinutes / 60)
        } else {
            getString(R.string.home_goal_target_minutes, state.goalMinutes)
        }
        binding.goalProgress.progress = state.progressPercent
        binding.goalCaptionText.text = when {
            state.progressPercent >= 100 -> getString(R.string.home_goal_caption_done)
            state.completedMinutes == 0 -> getString(R.string.home_goal_caption_start)
            else -> getString(R.string.home_goal_caption_progress, state.progressPercent)
        }
        binding.pendingValueText.text = state.pendingCount.toString()
        binding.missedValueText.text = state.missedCount.toString()

        binding.upcomingText.text = if (state.upcoming.isEmpty()) {
            getString(R.string.home_upcoming_empty)
        } else {
            state.upcoming.joinToString("\n") { item ->
                getString(R.string.upcoming_line, formatWhen(item.startAt), item.title)
            }
        }

        binding.catSection.isVisible = state.assessments.isNotEmpty()
        val changed = catAdapter.submit(state.assessments)
        if (changed) {
            rebuildDots()
            binding.catPager.setCurrentItem(catAdapter.startPosition(), false)
            updateCarouselIndicators(binding.catPager.currentItem)
        }

        val cards = state.cards
        cardsAvailable = cards.available
        binding.flashcardCountText.text = when {
            cards.total == 0 -> getString(R.string.home_cards_empty)
            cards.available == 0 -> getString(R.string.cards_all_caught_up)
            else -> resources.getQuantityString(R.plurals.home_cards_available, cards.available, cards.available)
        }
        binding.flashcardDetailText.text = if (cards.available > 0) {
            getString(R.string.cards_due_detail, cards.due, cards.newCards)
        } else {
            getString(R.string.home_cards_hint)
        }

        binding.bellBadge.isVisible = state.unreadNotifications > 0
        binding.bellBadge.text = if (state.unreadNotifications > 9) "9+" else state.unreadNotifications.toString()

        val countdown = state.countdown
        if (countdown == null) {
            binding.countdownTitleText.text = getString(R.string.home_countdown_empty)
            binding.countdownTimeText.text = getString(R.string.home_countdown_hint)
        } else {
            binding.countdownTitleText.text = countdown.title
            binding.countdownTimeText.text = getString(
                R.string.home_countdown_left,
                CountdownFormat.short(requireContext(), countdown.dueAt)
            )
        }

        binding.readingTargetText.text = getString(R.string.reading_target_chip, state.readingTarget)
        binding.readingValueText.text = emphasizeFirstWord(
            text = getString(R.string.reading_today_value, state.readingPages, state.readingTarget),
            bigSp = 24,
            smallSp = 14,
            restColor = requireContext().getColor(R.color.sc_text_secondary)
        )
        binding.readingProgress.progress =
            if (state.readingTarget <= 0) 0
            else (state.readingPages * 100 / state.readingTarget).coerceIn(0, 100)
    }

    /** Makes the first word (the number) large and the rest smaller and softer. */
    private fun emphasizeFirstWord(text: String, bigSp: Int, smallSp: Int, restColor: Int): CharSequence {
        val end = text.indexOf(' ').let { if (it < 0) text.length else it }
        return SpannableString(text).apply {
            setSpan(AbsoluteSizeSpan(bigSp, true), 0, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (end < text.length) {
                setSpan(AbsoluteSizeSpan(smallSp, true), end, text.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(ForegroundColorSpan(restColor), end, text.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    /** One dot per assessment; with a long list the dots would crowd, so they are skipped. */
    private fun rebuildDots() {
        val total = catAdapter.realCount
        val container = binding.catDots
        container.removeAllViews()
        if (total !in 2..MAX_DOTS) {
            container.isVisible = false
            return
        }
        container.isVisible = true
        repeat(total) {
            val dot = View(requireContext())
            dot.layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            }
            dot.setBackgroundResource(R.drawable.bg_dot)
            container.addView(dot)
        }
    }

    private fun updateCarouselIndicators(position: Int) {
        val total = catAdapter.realCount
        val several = total > 1
        binding.catCounter.isVisible = several
        binding.catPrev.isVisible = several
        binding.catNext.isVisible = several
        if (total == 0) return

        val index = position % total
        binding.catCounter.text = getString(R.string.cat_counter, index + 1, total)
        binding.catTotalChip.text = getString(R.string.home_assessments_total, total)

        val context = requireContext()
        val accent = catAdapter.accentColorAt(context, position)
        val idle = context.getColor(R.color.sc_text_secondary)
        for (i in 0 until binding.catDots.childCount) {
            val dot = binding.catDots.getChildAt(i)
            val active = i == index
            dot.layoutParams = (dot.layoutParams as LinearLayout.LayoutParams).apply {
                width = dp(if (active) 18 else 6)
            }
            dot.backgroundTintList = ColorStateList.valueOf(if (active) accent else idle)
            dot.alpha = if (active) 1f else 0.35f
        }
    }

    private fun formatWhen(millis: Long): String {
        val zone = ZoneId.systemDefault()
        val dateTime = Instant.ofEpochMilli(millis).atZone(zone)
        val today = LocalDate.now(zone)
        return when (dateTime.toLocalDate()) {
            today -> dateTime.format(timeFormatter)
            today.plusDays(1) -> "${getString(R.string.day_tomorrow)}, ${dateTime.format(timeFormatter)}"
            else -> dateTime.format(dayTimeFormatter)
        }
    }

    private fun updateGreeting() {
        val greetingRes = when (LocalTime.now().hour) {
            in 5..11 -> R.string.greeting_morning
            in 12..16 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        }
        binding.greetingText.text =
            getString(R.string.greeting_format, getString(greetingRes), userName)
    }

    override fun onDestroyView() {
        binding.catPager.adapter = null
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val MAX_DOTS = 10
    }
}
