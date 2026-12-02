package com.example.project

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.project.chores.ChoresViewModel
import com.example.project.chores.navigation.ChoresApp
import com.example.project.reminders.ReminderNotifier
import com.example.project.settings.SettingsViewModel
import com.example.project.settings.ThemeMode
import com.example.project.ui.theme.ProjectTheme

class MainActivity : ComponentActivity() {
    private var showChoresRequest by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent?.action == ReminderNotifier.ACTION_SHOW_CHORES) {
            showChoresRequest++
        }
        enableEdgeToEdge()

        setContent {
            val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
            val themeMode by settingsViewModel.theme.collectAsStateWithLifecycle()

            themeMode?.let { mode ->
                val darkTheme = mode.isDark()

                LaunchedEffect(darkTheme) {
                    val barStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }
                    enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                }

                ProjectTheme(darkTheme = darkTheme) {
                    val choresViewModel: ChoresViewModel = viewModel(factory = ChoresViewModel.Factory)
                    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                        choresViewModel.refreshToday()
                    }
                    ChoresApp(viewModel = choresViewModel, showChoresRequest = showChoresRequest)
                }
            }
        }
    }

    public override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ReminderNotifier.ACTION_SHOW_CHORES) showChoresRequest++
    }
}

@Composable
private fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}
