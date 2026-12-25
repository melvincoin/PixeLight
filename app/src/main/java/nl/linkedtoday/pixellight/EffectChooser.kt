package nl.linkedtoday.pixellight

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

@Composable
internal fun EffectChooser(
    selected: Pattern,
    options: List<Pattern>,
    onSelect: (Pattern) -> Unit,
    look: Ambient = Ambient(pattern = selected),
    presets: List<Preset>? = null,
    onPreset: (Ambient) -> Unit = {},
    browse: Boolean = false,
    browsed: () -> Unit = {},
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var saved by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(browse) {
        if (browse) { saved = false; open = true; browsed() }
    }
    Surface(onClick = { saved = false; open = true }, modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Row(Modifier.heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.GridView, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Caption(stringResource(R.string.choose_effect))
                Text(stringResource(selected.labelRes), style = MaterialTheme.typography.titleMedium)
            }
            Box(Modifier.width(78.dp)) { PreviewBand(look, 28, false) }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
        }
    }
    if (presets != null && presets.isNotEmpty()) TextButton({ saved = true; open = true }) {
        Icon(Icons.Rounded.BookmarkBorder, null)
        Spacer(Modifier.width(Gap))
        Text(stringResource(R.string.rules_use_saved_look))
    }
    if (open) FullPage(stringResource(R.string.choose_effect), { open = false }) {
        val studio = LocalStudio.current
        var favorites by rememberSaveable { mutableStateOf(false) }
        val haptic = LocalHapticFeedback.current
        FlowRow(Modifier.padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(Gap)) {
            Choice(stringResource(R.string.all_effects), !favorites && !saved) { favorites = false; saved = false }
            Choice(stringResource(R.string.favorites_title), favorites) { favorites = true; saved = false }
            if (presets != null) Choice(stringResource(R.string.style_presets), saved) { saved = true; favorites = false }
        }
        val visible = options.filter { !favorites || it.key in studio.favorites }
        val available = presets.orEmpty().filter { it.ambient.pattern in options || it.ambient.pattern == Pattern.CUSTOM }
        if (saved && available.isEmpty() || favorites && visible.isEmpty()) {
            Caption(stringResource(if (saved) R.string.rules_saved_look_empty else R.string.add_favorites),
                Modifier.padding(Gutter))
        }
        key(saved, favorites) {
            LazyVerticalGrid(columns = GridCells.Adaptive((138 * LocalDensity.current.fontScale.coerceAtLeast(1f)).dp),
                modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(Gutter),
                horizontalArrangement = Arrangement.spacedBy(Gap), verticalArrangement = Arrangement.spacedBy(Gap)) {
                if (saved) items(available, key = { it.name }) { preset ->
                    EffectTile(preset.ambient, preset.name, preset.ambient == look, onClick = {
                        onPreset(preset.ambient)
                        open = false
                    })
                } else items(visible, key = { it.key }) { effect ->
                    val sample = look.copy(pattern = effect)
                    EffectTile(sample, stringResource(effect.labelRes), selected == effect, onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelect(effect)
                        open = false
                    }, star = true)
                }
            }
        }
    }
}

@Composable
internal fun EffectTile(look: Ambient, title: String, chosen: Boolean, onClick: () -> Unit, star: Boolean = false) {
    val studio = LocalStudio.current
    val scheme = MaterialTheme.colorScheme
    Surface(onClick, Modifier.fillMaxWidth().semantics { selected = chosen },
        color = if (chosen) scheme.primaryContainer else scheme.surfaceContainer,
        border = if (chosen) BorderStroke(2.dp, scheme.primary) else null,
        shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { PreviewBand(look, 34) }
                if (star) {
                    val marked = look.pattern.key in studio.favorites
                    IconToggleButton(marked, { studio.favorite(look.pattern.key) }) {
                        Icon(if (marked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            stringResource(R.string.favorite), tint = if (marked) scheme.primary else scheme.onSurfaceVariant)
                    }
                }
            }
            Row(Modifier.heightIn(min = 34.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                if (chosen) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
            }
        }
    }
}
