package com.example.latinlearner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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

private enum class Section(val label: Int, val iconRes: Int) {
    READER(R.string.nav_reader, R.drawable.ic_nav_reader),
    STUDY(R.string.nav_study, R.drawable.ic_nav_study),
    SETTINGS(R.string.nav_settings, R.drawable.ic_nav_settings),
}

/** Light blue for the round selected-tab highlight, sampled from the cog icon. */
private val SelectedHighlightBlue = Color(0xFF8FB8D8)

@Composable
private fun AppRoot() {
    var section by rememberSaveable { mutableStateOf(Section.READER) }
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),   // screens handle their own top inset
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.background,
                tonalElevation = -10.dp,
                modifier = Modifier.height(80.dp),
            ) {
                listOf(Section.READER, Section.STUDY).forEach { s ->
                    val selected = section == s
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Circular click target so the ripple stays round
                        // instead of flashing across the whole tab width.
                        Box(
                            Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Tab) { section = s },
                            contentAlignment = Alignment.Center,
                        ) {
                            // Round highlight instead of the default pill indicator.
                            // Icons render at 32dp = exact 2x of the 16px viewport,
                            // so the pixel art stays crisp.
                            if (selected) {
                                Box(
                                    Modifier
                                        .size(56.dp)
                                        .background(
                                            SelectedHighlightBlue.copy(alpha = 0.5f),
                                            CircleShape,
                                        )
                                )
                            }
                            Icon(
                                painter = painterResource(s.iconRes),
                                contentDescription = stringResource(s.label),
                                tint = Color.Unspecified,
                                modifier = Modifier.size(32.dp),
                            )
                        }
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
            // Fades the bottom of the content into the bar color so scrolling text
            // dissolves behind the icons instead of stopping at a hard edge.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MaterialTheme.colorScheme.background),
                        )
                    ),
            )
        }
    }
}
