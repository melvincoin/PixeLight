package nl.linkedtoday.pixellight

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.selection.selectable

@Composable
fun ColorPicker(color: Int, onColor: (Int) -> Unit, label: String = stringResource(R.string.widget_colour)) {
    var editing by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        TextButton({ editing = true }) {
            Swatch(color, false)
            Spacer(Modifier.width(Gap))
            Text(hex(color))
            Icon(Icons.Rounded.Edit, stringResource(R.string.custom_colour), Modifier.padding(start = Gap).size(18.dp))
        }
    }
    FlowRow(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
        PRESET_COLORS.forEach { shade ->
            Box(Modifier.size(48.dp).clip(CircleShape)
                .selectable(color == shade, role = Role.RadioButton) { onColor(shade) }
                .semantics { contentDescription = hex(shade) }, contentAlignment = Alignment.Center) {
                Swatch(shade, color == shade)
            }
        }
    }
    if (editing) ExactColor(color, { editing = false }) { onColor(it); editing = false }
}

private fun hex(color: Int) = "#%06X".format(color and 0xffffff)

@Composable
private fun Swatch(shade: Int, checked: Boolean) {
    Box(Modifier.size(30.dp).background(Color(shade), CircleShape)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape), contentAlignment = Alignment.Center) {
        if (checked) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp).background(Color.Black, CircleShape), Color.White)
    }
}

@Composable
internal fun GradientControl(start: Int, end: Int, change: (Int, Int) -> Unit) {
    var endpoint by rememberSaveable { mutableIntStateOf(0) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..2) {
            if (i == 2) IconButton({ change(end, start) }) {
                Icon(Icons.Rounded.SwapHoriz, stringResource(R.string.gradient_swap))
            }
            Column(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable { endpoint = i }
                .padding(vertical = Gap), horizontalAlignment = Alignment.CenterHorizontally) {
                Caption(stringResource(if (i == 1) R.string.style_gradient_start else R.string.style_gradient_end))
                Text(hex(if (i == 1) start else end), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(20.dp).background(
        Brush.horizontalGradient(listOf(Color(start), Color(end))), CircleShape))
    if (endpoint != 0) ExactColor(if (endpoint == 1) start else end, { endpoint = 0 }) {
        if (endpoint == 1) change(it, end) else change(start, it)
        endpoint = 0
    }
}

@Composable
private fun ExactColor(initial: Int, back: () -> Unit, commit: (Int) -> Unit) {
    var draft by rememberSaveable { mutableIntStateOf(initial) }
    var hexText by rememberSaveable { mutableStateOf(hex(initial)) }
    fun rgb(c: Int) = listOf(16, 8, 0).joinToString(", ") { ((c ushr it) and 255).toString() }
    var rgbText by rememberSaveable { mutableStateOf(rgb(initial)) }
    var hue by rememberSaveable { mutableFloatStateOf(FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) }[0]) }
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(draft, it) }
    fun choose(c: Int) {
        draft = c
        hexText = hex(c)
        rgbText = rgb(c)
        val next = FloatArray(3).also { android.graphics.Color.colorToHSV(c, it) }
        if (next[1] > 0) hue = next[0]
    }
    val valid = parseLedColor(hexText) == draft && parseLedColor(rgbText) == draft
    FullPage(stringResource(R.string.custom_colour), back, if (valid) ({ commit(draft) }) else null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Gutter),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PreviewBand(Ambient(pattern = Pattern.SOLID, color = draft, brightness = 1f), 60)
            FlowRow(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                PRESET_COLORS.forEach { c ->
                    Box(Modifier.size(48.dp).selectable(c == draft, role = Role.RadioButton) { choose(c) }
                        .semantics { contentDescription = hex(c) }, contentAlignment = Alignment.Center) { Swatch(c, c == draft) }
                }
            }
            val hueLabel = stringResource(R.string.hue_name)
            Caption(hueLabel)
            Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().height(22.dp).background(
                    Brush.horizontalGradient((0..6).map { Color(Renderer.hsv(it * 60f)) }), CircleShape))
                Slider(hue, {
                    hue = it
                    choose(android.graphics.Color.HSVToColor(floatArrayOf(hue, hsv[1], hsv[2])))
                }, Modifier.semantics { contentDescription = hueLabel }, valueRange = 0f..360f,
                    colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.onSurface,
                        activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent))
            }
            for (index in 1..2) {
                PixelSlider(stringResource(if (index == 1) R.string.widget_saturation else R.string.widget_intensity),
                    hsv[index], 0f..1f, {
                        hsv[0] = hue
                        hsv[index] = it
                        choose(android.graphics.Color.HSVToColor(hsv))
                    }) { stringResource(R.string.widget_percent, (it * 100).toInt()) }
            }
            OutlinedTextField(hexText, {
                hexText = it.take(9)
                if (',' !in hexText) parseLedColor(hexText)?.let(::choose)
            }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.color_hex)) },
                isError = ',' in hexText || parseLedColor(hexText) == null)
            OutlinedTextField(rgbText, {
                rgbText = it.take(24)
                if (',' in rgbText) parseLedColor(rgbText)?.let { c -> draft = c; hexText = hex(c)
                    hue = FloatArray(3).also { values -> android.graphics.Color.colorToHSV(c, values) }[0] }
            }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.color_rgb)) },
                isError = ',' !in rgbText || parseLedColor(rgbText) == null)
        }
    }
}
