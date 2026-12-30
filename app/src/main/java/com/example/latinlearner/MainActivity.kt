package com.example.latinlearner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.latinlearner.data.wordbase.WordbaseRepository
import com.example.latinlearner.ui.ReaderScreen
import com.example.latinlearner.ui.settings.SettingsScreen
import com.example.latinlearner.ui.study.StudyScreen
import com.example.latinlearner.ui.theme.ArtCraftTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Checks the weekly goal on every app open, not just cold launches: creates it
        // on first launch, then recalculates whenever a Sunday has passed since it was
        // stored. Because every read happens in a session that opened the app, a reset
        // (which needs 2+ elapsed Sundays) can never co-occur with reads since the
        // last Sunday.
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                WordbaseRepository.create(this@MainActivity).ensureWeeklyGoal()
            }
        }
        setContent { ArtCraftTheme { AppRoot() } }
    }
}

private enum class Section(val label: Int, val icon: ImageVector) {
    READER(R.string.nav_reader, Icons.Filled.Home),
    STUDY(R.string.nav_study, Icons.Filled.Edit),
    SETTINGS(R.string.nav_settings, Icons.Filled.Settings),
}

@Composable
private fun AppRoot() {
    var section by rememberSaveable { mutableStateOf(Section.READER) }
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),   // screens handle their own top inset
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline,
                    thickness = 1.dp,
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = -10.dp,
                    modifier = Modifier.height(96.dp),
                ) {
                    listOf(Section.READER, Section.STUDY).forEach { s ->
                        NavigationBarItem(
                            selected = section == s,
                            onClick = { section = s },
                            icon = {
                                Icon(
                                    s.icon,
                                    contentDescription = null,
                                )
                            },
                            label = {
                                Text(
                                    stringResource(s.label),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (section) {
                Section.READER -> ReaderScreen(onOpenSettings = { section = Section.SETTINGS })
                Section.STUDY -> StudyScreen()
                Section.SETTINGS -> SettingsScreen()
            }
        }
    }
}
