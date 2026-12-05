package com.studycompanion

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.studycompanion.databinding.ActivityMainBinding
import com.studycompanion.data.repository.NotificationInboxRepository
import com.studycompanion.notifications.ReminderIntents
import com.studycompanion.ui.common.PlannerFocus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var plannerFocus: PlannerFocus
    @Inject lateinit var inbox: NotificationInboxRepository
    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Keep content out from under the status bar. The bottom nav handles the bottom inset itself.
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            binding.navHostFragment.updatePadding(top = bars.top, left = bars.left, right = bars.right)
            insets
        }

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHost.navController
        binding.bottomNav.setupWithNavController(navController)

        // Settings is not one of the five tabs, so hide the bottom bar there.
        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.navBar.isVisible =
                destination.id != R.id.settingsFragment &&
                destination.id != R.id.noteEditorFragment &&
                destination.id != R.id.flashcardReviewFragment &&
                destination.id != R.id.quizTakeFragment &&
                destination.id != R.id.quizGenerateFragment &&
                destination.id != R.id.flashcardGenerateFragment &&
                destination.id != R.id.notificationsFragment
        }

        // A tapped notification brings its destination along; open it on a fresh start.
        if (savedInstanceState == null) openFromNotification(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openFromNotification(intent)
    }

    /** Takes the user to the screen the tapped notification is about. */
    private fun openFromNotification(source: Intent?) {
        val intent = source ?: return
        // Opening the notification also marks its entry in the in-app inbox as read.
        val systemId = intent.getIntExtra(ReminderIntents.EXTRA_SYSTEM_ID, 0)
        if (systemId != 0) {
            lifecycleScope.launch { inbox.markReadBySystemId(systemId) }
            intent.removeExtra(ReminderIntents.EXTRA_SYSTEM_ID)
        }
        when (intent.getStringExtra(ReminderIntents.EXTRA_OPEN)) {
            ReminderIntents.OPEN_ASSESSMENT -> {
                val id = intent.getLongExtra(ReminderIntents.EXTRA_ASSESSMENT_ID, -1L)
                if (id > 0) plannerFocus.request(id) else plannerFocus.requestTab(1)
                selectTab(R.id.plannerFragment)
            }
            ReminderIntents.OPEN_REMINDERS -> {
                plannerFocus.requestTab(2)
                selectTab(R.id.plannerFragment)
            }
            ReminderIntents.OPEN_SESSIONS -> {
                plannerFocus.requestTab(0)
                selectTab(R.id.plannerFragment)
            }
            ReminderIntents.OPEN_FOCUS -> selectTab(R.id.focusFragment)
            else -> return
        }
        // Handled once; a rotation or a later return to the app must not repeat it.
        intent.removeExtra(ReminderIntents.EXTRA_OPEN)
    }

    /** Switches bottom tab exactly as if the user tapped it. */
    fun selectTab(destinationId: Int) {
        binding.bottomNav.selectedItemId = destinationId
    }
}