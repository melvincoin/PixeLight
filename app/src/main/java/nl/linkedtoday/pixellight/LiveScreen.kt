package nl.linkedtoday.pixellight

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun ConnectionBadge(store: Store, open: () -> Unit) {
    val status by store.status.collectAsStateWithLifecycle()
    val transport by store.activeTransport.collectAsStateWithLifecycle()
    val connected = store.isRendererConnectedForUi(status)
    val label = if (connected) stringResource(R.string.connection_on, stringResource(transport.labelRes), status.ledCount)
        else stringResource(R.string.connection_off)
    TextButton(onClick = open) {
        Icon(if (connected) Icons.Rounded.Link else Icons.Rounded.LinkOff, stringResource(R.string.connection),
            Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun LiveScreen(store: Store, onOpenSetup: () -> Unit, browse: () -> Unit, openRules: (Boolean) -> Unit, edit: (Pattern?) -> Unit) {
    val studio = LocalStudio.current
    val enabled by store.enabled.collectAsStateWithLifecycle()
    val ambient by store.ambient.collectAsStateWithLifecycle()
    val status by store.status.collectAsStateWithLifecycle()
    val rules by store.rules.collectAsStateWithLifecycle()
    val suppression by store.suppression.collectAsStateWithLifecycle()
    val test by store.previewLook.collectAsStateWithLifecycle()
    val connected = store.isRendererConnectedForUi(status)
    val profile = rememberDeviceProfile()
    val shown = test ?: ambient
    val summary = when {
        !profile.hasHiLight -> stringResource(R.string.live_status_unavailable)
        !enabled -> stringResource(R.string.live_toggle_system)
        !connected -> stringResource(R.string.connection_off)
        status.resting -> stringResource(R.string.live_status_resting)
        test != null -> stringResource(R.string.live_status_testing, stringResource(shown.pattern.labelRes))
        suppression != null -> stringResource(R.string.live_status_paused, stringResource(suppression!!.shortRes))
        status.sessionOpen -> stringResource(R.string.session_active)
        status.ambientHeld -> stringResource(R.string.live_safety_timed_out)
        ambient.pattern == Pattern.OFF -> stringResource(R.string.session_idle)
        else -> stringResource(R.string.home_request, stringResource(ambient.pattern.labelRes))
    }
    PixelCard(tone = 2) {
        PixelToggleRow(stringResource(R.string.light_control), summary, enabled) { store.setEnabled(it) }
        if (enabled && !connected) TextButton(onOpenSetup) { Text(stringResource(R.string.connection)) }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            DeviceHero(shown.pattern, shown, true, profile = profile,
                heightDp = (maxWidth.value * .45f).toInt().coerceIn(118, 220))
            Text(stringResource(R.string.simulation), modifier = Modifier.align(Alignment.TopStart)
                .padding(start = 12.dp, top = 8.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
        LedStrip(shown.pattern, shown, heightDp = 32)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { edit(null) },
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Caption(stringResource(R.string.current_effect))
                Text(stringResource(ambient.pattern.labelRes), style = MaterialTheme.typography.titleMedium)
            }
            if (ambient.pattern != Pattern.OFF) Text(stringResource(R.string.common_percent, (ambient.brightness * 100).toInt()))
            IconButton({ edit(null) }) { Icon(Icons.Rounded.Edit, stringResource(R.string.common_edit)) }
        }
    }
    Column(Modifier.padding(horizontal = Gutter, vertical = Gap), verticalArrangement = Arrangement.spacedBy(Gap)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.favorites_title), style = MaterialTheme.typography.titleMedium)
            TextButton(browse) { Text(stringResource(R.string.all_effects)) }
        }
        val favorites = Pattern.entries.filter { it.key in studio.favorites }
        if (favorites.isEmpty()) Caption(stringResource(R.string.add_favorites))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val count = (maxWidth.value / (104 * LocalDensity.current.fontScale)).toInt().coerceIn(1, 4)
            Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
                favorites.chunked(count).forEach { group ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                        group.forEach { effect ->
                            Box(Modifier.weight(1f)) {
                                EffectTile(ambient.copy(pattern = effect), stringResource(effect.labelRes),
                                    effect == ambient.pattern, { edit(effect) })
                            }
                        }
                        repeat(count - group.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    PixelCard {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { openRules(false) },
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.tab_apps), style = MaterialTheme.typography.titleMedium)
                Caption(stringResource(R.string.live_rules_on_count, rules.count { it.enabled }))
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
        }
        FilledTonalButton({ openRules(true) }, Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Add, null)
            Text(stringResource(R.string.rules_add))
        }
    }
}
