package nl.linkedtoday.pixellight

import android.app.LocaleManager
import android.content.Intent
import androidx.core.net.toUri
import android.os.LocaleList
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun ExactColor(color: Int, onColor: (Int) -> Unit) {
    var value by rememberSaveable(color) { mutableStateOf("#%06X".format(color and 0xffffff)) }
    val parsed = parseLedColor(value)
    OutlinedTextField(value, { value = it.take(24) }, Modifier.fillMaxWidth(),
        singleLine = true, isError = parsed == null,
        label = { Text(stringResource(R.string.exact_color)) },
        trailingIcon = {
            TextButton({ parsed?.let(onColor) }, enabled = parsed != null) {
                Text(stringResource(R.string.use_color))
            }
        })
}

@Composable
internal fun LedSelection(look: Ambient, mask: Int, select: (Int) -> Unit, change: (Ambient) -> Unit) {
    var copied by rememberSaveable { mutableStateOf<Int?>(null) }
    val index = mask.countTrailingZeroBits()
    val color = look.perLed[index]
    for (row in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        repeat(4) { col ->
            val i = row * 4 + col
            val bit = 1 shl i
            FilterChip(mask and bit != 0, { select((mask xor bit).takeIf { it != 0 } ?: bit) },
                label = { Text((i + 1).toString()) },
                leadingIcon = { Box(Modifier.size(16.dp).background(Color(look.perLed[i]), MaterialTheme.shapes.small)) })
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        TextButton({ select(255) }) { Text(stringResource(R.string.select_all)) }
        TextButton({ select(1 shl index) }) { Text(stringResource(R.string.single_led, index + 1)) }
        TextButton({ copied = color }) { Text(stringResource(R.string.copy_led, index + 1)) }
        TextButton({ copied?.let { change(look.paint(mask, it)) } }, enabled = copied != null) {
            Text(stringResource(R.string.paste_led))
        }
    }
    ColorPicker(color, { change(look.paint(mask, it)) })
}

@Composable
private fun Connection(store: Store) {
    val status by store.status.collectAsStateWithLifecycle()
    val active by store.activeTransport.collectAsStateWithLifecycle()
    Caption(if (store.isRendererConnectedForUi(status))
        stringResource(R.string.renderer_link, stringResource(active.labelRes), status.ledCount)
    else stringResource(R.string.no_link))
}

@Composable
internal fun HomeControls(store: Store, look: Ambient, edit: (Ambient) -> Unit, setup: () -> Unit) {
    val studio = LocalStudio.current
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Connection(store)
                Caption(stringResource(R.string.configured, stringResource(look.pattern.labelRes),
                    (look.brightness * 100).toInt()))
            }
            TextButton(setup) { Text(stringResource(R.string.connection)) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pattern.entries.filter { it.key in studio.favorites }.forEach { effect ->
                AssistChip({ edit(look.copy(pattern = effect)) }, { Text(stringResource(effect.labelRes)) })
            }
        }
        Caption(stringResource(R.string.simulation))
    }
}

@Composable
private fun TestLight(store: Store, look: Ambient) {
    val studio = LocalStudio.current
    val enabled by store.enabled.collectAsStateWithLifecycle()
    val status by store.status.collectAsStateWithLifecycle()
    val launch = rememberPreviewLauncher(store)
    val ready = enabled && store.isRendererConnectedForUi(status)
    FilledTonalButton({
        launch(look.pattern, look.color, look.speedMs, look.brightness, studio.duration, look)
    }, enabled = ready && look.pattern != Pattern.OFF) {
        Text(stringResource(R.string.real_test, formatDuration(studio.duration)))
    }
    if (!ready) Caption(stringResource(R.string.need_link))
}

@Composable
internal fun StudioControls(store: Store, look: Ambient, change: (Ambient) -> Unit) {
    val studio = LocalStudio.current
    val applied by store.ambient.collectAsStateWithLifecycle()
    val key = look.pattern.key
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        FilterChip(key in studio.favorites, { studio.favorite(key) },
            label = { Text(stringResource(R.string.favorite)) })
        TextButton({ change(studio.defaults) }) { Text(stringResource(R.string.reset_edit)) }
        TextButton({ change(applied) }, enabled = applied != look) { Text(stringResource(R.string.undo_edit)) }
    }
    Caption(stringResource(R.string.apply_hint))
    Button({ store.setAmbient(look) }, enabled = applied != look) { Text(stringResource(R.string.apply_effect)) }
    TestLight(store, look)
}

@Composable
internal fun AppearanceSettings() {
    val studio = LocalStudio.current
    val ctx = LocalContext.current
    val locales = ctx.getSystemService(LocaleManager::class.java)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Appearance.entries.forEach {
            FilterChip(it == studio.appearance, { studio.appearance(it) }, { Text(stringResource(it.title)) })
        }
    }
    ToggleRow(stringResource(R.string.motion), studio.motion, onChange = studio::animate)
    Caption(stringResource(R.string.language))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("", "nl", "en", "ja").forEach { tag ->
            FilterChip(locales.applicationLocales.get(0)?.language.orEmpty() == tag,
                { locales.applicationLocales = LocaleList.forLanguageTags(tag) },
                { Text(if (tag.isEmpty()) stringResource(R.string.follow_system)
                    else java.util.Locale.forLanguageTag(tag).getDisplayLanguage(java.util.Locale.forLanguageTag(tag))) })
        }
    }
    SectionTitle(stringResource(R.string.new_defaults))
    val defaults = studio.defaults
    PixelSlider(stringResource(R.string.style_brightness), defaults.brightness, .05f..1f,
        { studio.configure(defaults.copy(brightness = it), studio.duration) }) {
        stringResource(R.string.common_percent, (it * 100).toInt())
    }
    PixelSlider(stringResource(R.string.cycle_speed), defaults.speedMs.toFloat(), 150f..8000f,
        { studio.configure(defaults.copy(speedMs = it.toInt()), studio.duration) }) { formatDuration(it.toInt()) }
    PixelSlider(stringResource(R.string.test_time), studio.duration.toFloat(), 1000f..10000f,
        { studio.configure(defaults, it.toInt()) }) { formatDuration(it.toInt()) }
}

@Composable
internal fun AboutActions() {
    val studio = LocalStudio.current
    val ctx = LocalContext.current
    Caption(stringResource(R.string.private_note, android.os.Build.VERSION.RELEASE))
    TextButton({ studio.advance(0) }) { Text(stringResource(R.string.restart)) }
    TextButton({ runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW,
        "https://github.com/melvincoin/PixeLight".toUri())) }.onFailure {
        android.widget.Toast.makeText(ctx, R.string.setup_no_browser, android.widget.Toast.LENGTH_SHORT).show()
    } }) { Text(stringResource(R.string.github)) }
    TextButton({ ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        ("package:" + ctx.packageName).toUri())) }) { Text(stringResource(R.string.manage_data)) }
}

@Composable
internal fun Welcome(store: Store, studio: Studio) {
    val ctx = LocalContext.current
    val step = studio.step.coerceIn(0, 7)
    val choice by store.transport.collectAsStateWithLifecycle()
    val state by store.shizuku.state.collectAsStateWithLifecycle()
    val look = remember { Ambient(pattern = Pattern.COMET, brightness = .35f) }
    val titles = listOf(R.string.welcome, R.string.simulation, R.string.connection,
        R.string.select_method, R.string.connect_help, R.string.setup_notif_title,
        R.string.try_light, R.string.ready)
    BackHandler(step > 0) { studio.advance(step - 1) }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            LinearProgressIndicator(progress = { (step + 1) / 8f }, modifier = Modifier.fillMaxWidth())
            Text(stringResource(titles[step]), style = MaterialTheme.typography.headlineSmall)
            key(step) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    LedStrip(look.pattern, look)
                    when (step) {
                        0 -> Text(stringResource(R.string.intro))
                        1 -> Text(stringResource(R.string.features))
                        2 -> {
                            Connection(store)
                            Text(stringResource(R.string.detection))
                        }
                        3 -> {
                            Text(stringResource(R.string.setup_transport_auto_note))
                            listOf(Transport.AUTO, Transport.SHIZUKU, Transport.ADB).forEach {
                                FilterChip(choice == it, { store.setTransport(it) }, { Text(stringResource(it.labelRes)) })
                            }
                        }
                        4 -> {
                            Connection(store)
                            if (choice != Transport.ADB) ShizukuCard(store, state)
                            if (choice != Transport.SHIZUKU) AdbCard(ctx)
                        }
                        5 -> {
                            Text(stringResource(R.string.permission_note))
                            OutlinedButton({ ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                                Text(stringResource(R.string.chat_open_notification_access))
                            }
                        }
                        6 -> {
                            Connection(store)
                            val enabled by store.enabled.collectAsStateWithLifecycle()
                            ToggleRow(stringResource(R.string.live_toggle_driving), enabled) { store.setEnabled(it) }
                            TestLight(store, look)
                        }
                        7 -> Text(stringResource(R.string.finish_note))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (step < 7) TextButton({ studio.advance(-1) }) { Text(stringResource(R.string.skip_setup)) }
                Button({ studio.advance(if (step == 7) -1 else step + 1) }) {
                    Text(stringResource(if (step == 7) R.string.tab_live else R.string.common_continue))
                }
            }
        }
    }
}

@Preview
@Preview(uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES, locale = "nl", fontScale = 1.3f)
@Composable
private fun SelectionPreview() {
    HiLightTheme { Surface { Column { LedSelection(Ambient(), 5, {}, {}) } } }
}
