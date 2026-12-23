package nl.linkedtoday.pixellight

import android.os.Bundle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.annotation.StringRes
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store.get(this)
        setContent {
            RefreshRendererStatus(store)
            val dynamic by store.dynamicColor.collectAsStateWithLifecycle()
            val studio = remember { Studio(applicationContext) }
            val dark = when (studio.appearance) {
                Appearance.SYSTEM -> isSystemInDarkTheme()
                Appearance.LIGHT -> false
                else -> true
            }
            window.decorView.windowInsetsController?.setSystemBarsAppearance(
                if (dark) 0 else android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
            )
            CompositionLocalProvider(LocalStudio provides studio, LocalMotion provides (studio.motion && android.animation.ValueAnimator.areAnimatorsEnabled())) {
                HiLightTheme(dynamicColor = dynamic, dark = dark, black = studio.appearance == Appearance.BLACK) {
                    if (studio.step >= 0 && intent?.action != OPEN_SETUP_ACTION) Welcome(store, studio)
                    else App(store, startInSetup = intent?.action == OPEN_SETUP_ACTION)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Store.get(this).apply {
            syncForegroundWatcher()
            refreshStatus()
        }
    }

    /** A test the user started by hand must not outlive the screen they started it from. */
    override fun onStop() {
        super.onStop()
        Store.get(this).stopPreview()
    }
}

internal enum class Tab(@StringRes val labelRes: Int, val icon: ImageVector) {
    LIVE(R.string.tab_live, Icons.Rounded.Home),
    APPS(R.string.tab_apps, Icons.Rounded.Notifications),
    AMBIENT(R.string.tab_style, Icons.Rounded.AutoAwesome),
    AUTO(R.string.tab_automation, Icons.Rounded.Schedule),
    SETUP(R.string.tab_setup, Icons.Rounded.DisplaySettings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App(store: Store, startInSetup: Boolean = false) {
    // saved, so a rotation or a recreated activity does not drop the user back on Live
    var tabIndex by rememberSaveable { mutableIntStateOf(if (startInSetup) Tab.SETUP.ordinal else 0) }
    val tab = restoredTab(tabIndex)
    var draft by rememberSaveable(stateSaver = lookSaver) { mutableStateOf(store.ambient.value) }
    val motion = LocalMotion.current
    val haptics = LocalHapticFeedback.current
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            // single-line bar: the hero already carries the visual weight
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.pixelight_mark),
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(if (tab == Tab.LIVE) R.string.app_name else tab.labelRes), style = MaterialTheme.typography.titleLarge)
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = {
                            if (tab != t) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            tabIndex = t.ordinal
                        },
                        icon = { Icon(t.icon, contentDescription = stringResource(t.labelRes)) },
                        label = if (LocalDensity.current.fontScale > 1.1f) null else ({
                            Text(stringResource(if (t == Tab.AUTO) R.string.short_automation else t.labelRes),
                                style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }),
                    )
                }
            }
        },
    ) { pad ->
        // AnimatedContent disposes the tab it leaves. Keep each tab's saved UI state (Setup's
        // open sections, scroll position) so coming back finds it as it was (#73).
        val tabStates = rememberSaveableStateHolder()
        // tabs slide in the direction of travel, like the system's pagers
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                if (!motion) return@AnimatedContent androidx.compose.animation.EnterTransition.None.togetherWith(androidx.compose.animation.ExitTransition.None)
                val forward = targetState.ordinal > initialState.ordinal
                val dir = if (forward) 1 else -1
                (slideInHorizontally(tween(320)) { w -> dir * w / 8 } + fadeIn(tween(220)))
                    .togetherWith(
                        slideOutHorizontally(tween(320)) { w -> -dir * w / 8 } + fadeOut(tween(160))
                    )
            },
            label = "tab",
            modifier = Modifier.padding(pad),
        ) { current ->
            tabStates.SaveableStateProvider(current.name) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    when (current) {
                        Tab.LIVE -> LiveScreen(store, onOpenSetup = { tabIndex = Tab.SETUP.ordinal }) {
                            draft = draft.copy(pattern = it.pattern)
                            tabIndex = Tab.AMBIENT.ordinal
                        }
                        Tab.AMBIENT -> AmbientScreen(store, draft) { draft = it }
                        Tab.AUTO -> SetupScreen(store, automation = true)
                        Tab.APPS -> AppRulesScreen(store)
                        Tab.SETUP -> SetupScreen(store)
                    }
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
private fun RefreshRendererStatus(store: Store) {
    // Tied to the lifecycle, not just the composition: a plain LaunchedEffect keeps its coroutine
    // running once the activity stops, so this polled the helper over binder and file I/O every 1.5s
    // in the background, for a screen nobody was looking at.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                store.refreshStatus()
                delay(1500)
            }
        }
    }
}
