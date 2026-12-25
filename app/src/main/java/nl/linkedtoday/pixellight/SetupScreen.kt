package nl.linkedtoday.pixellight

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.system.exitProcess

/**
 * Clears any renderer already holding the array, before a new one is started.
 *
 * Only one renderer may drive the LEDs, but nothing stops a second from opening its own session, and
 * a leftover one goes on pushing black — which wins over the live renderer, so the array stays dark
 * while every status readout insists it is working. Two ways in: running the start command twice
 * without a reboot, and a Shizuku user service, which is a daemon and survives both Shizuku being
 * stopped and this app being uninstalled.
 *
 * The reset enumerates `/proc`, accepts only the exact helper entry point or Shizuku process name,
 * sends cooperative TERM, and waits up to 6.5 seconds for exact exit. That exceeds Engine's bounded
 * four-second stop path. Launch is in the same phone-shell command and is skipped on any survivor,
 * so copying the setup command cannot create a second writer after a failed reset.
 */
private const val ADB_PHONE_RESET =
    "live=1; i=0; while [ ${'$'}i -lt 65 ] && [ -n \"${'$'}live\" ]; do live=\"\"; " +
        "for d in /proc/[0-9]*; do p=${'$'}{d#/proc/}; " +
        "c=${'$'}(tr \"\\000\" \" \" < ${'$'}d/cmdline 2>/dev/null); " +
        "if [ -z \"${'$'}c\" ]; then e=${'$'}(readlink ${'$'}d/exe 2>/dev/null); " +
        "x=${'$'}{e##*/}; if [ \"${'$'}x\" = app_process ] || " +
        "[ \"${'$'}x\" = app_process32 ] || " +
        "[ \"${'$'}x\" = app_process64 ]; then exit 1; fi; continue; fi; " +
        "set -- ${'$'}c; " +
        "x=${'$'}{1##*/}; if { { [ \"${'$'}x\" = app_process ] || " +
        "[ \"${'$'}x\" = app_process32 ] || [ \"${'$'}x\" = app_process64 ]; } && " +
        "[ \"${'$'}{2:-x}\" = / ] && " +
        "[ \"${'$'}{3:-x}\" = nl.linkedtoday.pixellight.core.AdbHelper ]; } || " +
        "[ \"${'$'}{1:-x}\" = nl.linkedtoday.pixellight:pixelight ]; then " +
        "kill -TERM ${'$'}p 2>/dev/null || exit 1; live=1; fi; done; " +
        "[ -n \"${'$'}live\" ] && sleep 0.1; i=${'$'}((i + 1)); done; " +
        "[ -z \"${'$'}live\" ] || exit 1"

private const val ADB_PHONE_RESET_CMD =
    "live=1; i=0; while [ ${'$'}i -lt 65 ] && [ ${'$'}live = 1 ]; do live=0; " +
        "for d in /proc/[0-9]*; do p=${'$'}{d#/proc/}; " +
        "c=${'$'}(tr '\\000' ' ' < ${'$'}d/cmdline 2>/dev/null); set -- ${'$'}c; " +
        "if [ ${'$'}# -eq 0 ]; then e=${'$'}(readlink ${'$'}d/exe 2>/dev/null); " +
        "x=${'$'}{e##*/}; if [ ${'$'}{x:-none} = app_process ] || " +
        "[ ${'$'}{x:-none} = app_process32 ] || [ ${'$'}{x:-none} = app_process64 ]; " +
        "then exit 1; fi; continue; fi; " +
        "x=${'$'}{1##*/}; if { { [ ${'$'}x = app_process ] || " +
        "[ ${'$'}x = app_process32 ] || [ ${'$'}x = app_process64 ]; } && " +
        "[ ${'$'}{2:-x} = / ] && " +
        "[ ${'$'}{3:-x} = nl.linkedtoday.pixellight.core.AdbHelper ]; } || " +
        "[ ${'$'}{1:-x} = nl.linkedtoday.pixellight:pixelight ]; then " +
        "kill -TERM ${'$'}p 2>/dev/null || exit 1; live=1; fi; done; " +
        "[ ${'$'}live = 1 ] && sleep 0.1; i=${'$'}((i + 1)); done; " +
        "[ ${'$'}live = 0 ] || exit 1"

const val ADB_RESET =
    "adb shell '$ADB_PHONE_RESET'"

/**
 * Starts the renderer out of the installed APK.
 *
 * Single quotes matter: they stop the desktop shell touching `$(...)`, so the *phone* resolves the
 * APK path with its own `pm`. Substituting on the desktop instead makes the command shell-specific —
 * it needs a second `adb shell`, it breaks on any adb that ends lines with CRLF (the trailing return
 * lands in CLASSPATH), and it cannot work in a Windows shell at all, where `head` and `cut` are
 * missing. All of those fail silently, with an empty log.
 *
 * Windows Command Prompt has no single quotes; [ADB_COMMAND_CMD] is the same thing with double ones.
 * Quoting keeps `|`, parentheses, redirects, and `&` away from cmd.exe, while cmd.exe leaves `$`
 * alone, so the phone receives and expands the command substitution.
 */
const val ADB_COMMAND =
    "adb shell '$ADB_PHONE_RESET; " +
        "instance=adb-${'$'}(cat /proc/sys/kernel/random/uuid); " +
        "CLASSPATH=${'$'}(pm path nl.linkedtoday.pixellight | head -1 | cut -d: -f2) " +
        "nohup app_process / nl.linkedtoday.pixellight.core.AdbHelper --owner adb " +
        "--instance \"${'$'}instance\" --exclusive > /data/local/tmp/pixelight.log 2>&1 &'"

/** The same pair for Windows Command Prompt, which does not understand single quotes. */
const val ADB_COMMAND_CMD =
    "adb shell \"$ADB_PHONE_RESET_CMD; " +
        "instance=adb-${'$'}(cat /proc/sys/kernel/random/uuid); " +
        "CLASSPATH=${'$'}(pm path nl.linkedtoday.pixellight | head -1 | cut -d: -f2) " +
        "nohup app_process / nl.linkedtoday.pixellight.core.AdbHelper --owner adb " +
        "--instance ${'$'}instance --exclusive > /data/local/tmp/pixelight.log 2>&1 &\""

@Composable
fun SetupScreen(store: Store, automation: Boolean = false, openConnection: Boolean = false, opened: () -> Unit = {}) {
    val ctx = LocalContext.current
    val resources = LocalResources.current
    val status by store.status.collectAsStateWithLifecycle()
    val masterEnabled by store.enabled.collectAsStateWithLifecycle()
    val manualCleanupPending by store.manualLedCleanupPending.collectAsStateWithLifecycle()
    val manualCleanupInProgress = manualCleanupPending ||
        (status.blackClearPending && status.blackClearCycleSource == "manual")
    val transport by store.transport.collectAsStateWithLifecycle()
    val shizukuState by store.shizuku.state.collectAsStateWithLifecycle()
    val notifyShizukuLoss by store.shizukuRecovery.enabled.collectAsStateWithLifecycle()
    val rootState by store.root.state.collectAsStateWithLifecycle()
    val priority by store.priority.collectAsStateWithLifecycle()
    val dynamicColor by store.dynamicColor.collectAsStateWithLifecycle()
    val timeoutMs by store.ambientTimeoutMs.collectAsStateWithLifecycle()
    val quietEnabled by store.quietEnabled.collectAsStateWithLifecycle()
    val quietStart by store.quietStart.collectAsStateWithLifecycle()
    val quietEnd by store.quietEnd.collectAsStateWithLifecycle()
    val quietByDay by store.quietByDay.collectAsStateWithLifecycle()
    val quietDays by store.quietDays.collectAsStateWithLifecycle()
    val batteryGuard by store.batteryGuard.collectAsStateWithLifecycle()
    val batteryMinPct by store.batteryMinPct.collectAsStateWithLifecycle()
    val saverGuard by store.saverGuard.collectAsStateWithLifecycle()
    val suppression by store.suppression.collectAsStateWithLifecycle()
    val respectDnd by store.respectDnd.collectAsStateWithLifecycle()
    val quietDim by store.quietDim.collectAsStateWithLifecycle()
    val quietDimPct by store.quietDimPct.collectAsStateWithLifecycle()
    val screenOffOnly by store.screenOffOnly.collectAsStateWithLifecycle()
    val faceDownOnly by store.faceDownOnly.collectAsStateWithLifecycle()
    val faceDownNoticeAccepted by store.faceDownNoticeAccepted.collectAsStateWithLifecycle()
    val faceDownState by store.faceDownState.collectAsStateWithLifecycle()
    val faceDownSensorAvailable = remember(ctx) { ForegroundWatcher.hasFaceDownSensor(ctx) }
    val glowSuppression = suppression?.takeIf {
        it.settingsSection() == SettingsSuppressionSection.GLOW
    }
    val pauseSuppression = suppression?.takeIf {
        it.settingsSection() == SettingsSuppressionSection.PAUSE
    }

    var notifAccess by remember { mutableStateOf(hasNotificationAccess(ctx)) }
    var usageAccess by remember { mutableStateOf(ForegroundWatcher.hasUsageAccess(ctx)) }
    var forgetting by remember { mutableStateOf(false) }
    var selfTestCountdown by remember { mutableIntStateOf(0) }
    var selfTestWarning by remember { mutableStateOf<String?>(null) }
    var confirmingFaceDown by remember { mutableStateOf(false) }
    val setupScope = rememberCoroutineScope()
    val conversations by store.conversations.collectAsStateWithLifecycle()
    val notificationPermission = android.Manifest.permission.POST_NOTIFICATIONS
    val requestTestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) selfTestWarning = null
    }
    val requestRecoveryPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) store.setNotifyShizukuLoss(true)
    }

    val testWarning: (Boolean) -> String? = { scheduling ->
        val reason = store.notificationTestSuppressionReason(scheduling)
        val notificationManager = ctx.getSystemService(android.app.NotificationManager::class.java)
        when {
            !store.enabled.value -> resources.getString(R.string.setup_test_blocked_hilight_off)
            !hasNotificationAccess(ctx) -> resources.getString(R.string.setup_test_needs_listener)
            store.respectDnd.value && store.deviceSignals.inDoNotDisturb ->
                resources.getString(R.string.setup_test_blocked_dnd)
            !notificationManager.areNotificationsEnabled() ||
                notificationManager.getNotificationChannel("pixelight_selftest")?.importance ==
                android.app.NotificationManager.IMPORTANCE_NONE ->
                resources.getString(R.string.setup_test_needs_notifications)
            reason != null -> resources.getString(
                R.string.test_blocked_by_guard, resources.getString(reason.shortRes),
            )
            else -> null
        }
    }
    val postSelfTest: () -> Unit = {
        val warning = testWarning(false)
        selfTestWarning = warning
        if (warning == null) postSelfTestNotification(ctx.applicationContext)
        else Toast.makeText(ctx.applicationContext, warning, Toast.LENGTH_LONG).show()
    }

    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
            notifAccess = hasNotificationAccess(ctx)
            usageAccess = ForegroundWatcher.hasUsageAccess(ctx)
            store.shizuku.refresh()
            onPauseOrDispose { }
    }

    val rootPresent = rootState in setOf(
        RootBackend.State.AVAILABLE,
        RootBackend.State.REQUESTING,
        RootBackend.State.STARTING,
        RootBackend.State.RUNNING,
    )
    val rendererConnected = store.isRendererConnectedForUi(status)

    val studio = LocalStudio.current
    val method by store.activeTransport.collectAsStateWithLifecycle()
    if (!automation) {
        SettingsCategory(R.string.setup_appearance_title, Icons.Rounded.Palette, stringResource(studio.appearance.title)) {
            PixelCard {
                AppearanceSettings()
                ToggleRow(stringResource(R.string.setup_wallpaper_colours), dynamicColor, onChange = store::setDynamicColor)
            }
        }
        SettingsCategory(R.string.language, Icons.Rounded.Language, resources.configuration.locales[0].displayLanguage) {
            PixelCard { LanguageSettings() }
        }
        SettingsCategory(R.string.new_defaults, Icons.Rounded.Tune, formatDuration(studio.duration)) {
            PixelCard { RuleDefaults() }
        }
        SettingsCategory(R.string.setup_category_connection, Icons.Rounded.Link,
            if (rendererConnected) stringResource(method.labelRes) else stringResource(R.string.setup_category_needs_attention),
            openConnection, opened) {
            if (rootPresent) {
                PixelCard(tone = 2) {
                    SectionTitle(
                        stringResource(R.string.setup_root_title),
                        trailing = {
                            LivePill(
                                stringResource(
                                    if (rootState == RootBackend.State.RUNNING)
                                        R.string.setup_root_active else R.string.setup_root_available
                                ),
                                ok = rootState == RootBackend.State.RUNNING && rendererConnected,
                            )
                        },
                    )
                    Caption(
                        stringResource(
                            when (rootState) {
                                RootBackend.State.AVAILABLE -> if (masterEnabled && !rendererConnected)
                                    R.string.setup_root_disconnected_body else R.string.setup_root_available_body
                                RootBackend.State.REQUESTING -> R.string.setup_root_requesting_body
                                RootBackend.State.STARTING -> R.string.setup_root_starting_body
                                else -> R.string.setup_root_active_body
                            }
                        )
                    )
                    if (rootState == RootBackend.State.AVAILABLE) {
                        if (store.root.errorText() != null) Caption(stringResource(R.string.setup_root_error_body))
                    }
                    if (rootRetryVisible(rootState, rendererConnected)) {
                        Caption(stringResource(R.string.setup_led_cleanup_renderer_unavailable))
                        TextButton(onClick = store::retryRoot) {
                            ButtonLabel(stringResource(R.string.setup_root_retry))
                        }
                    }
                }
            } else {
                PixelCard(tone = 2) {
                    SectionTitle(stringResource(R.string.setup_privileged_title))
                    val selectable = listOf(Transport.AUTO, Transport.SHIZUKU, Transport.ADB)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                        selectable.forEach { option ->
                            Choice(stringResource(option.labelRes), option == transport) { store.setTransport(option) }
                        }
                    }
                    if (rootState == RootBackend.State.DENIED || rootState == RootBackend.State.ERROR) {
                        Caption(
                            stringResource(R.string.setup_root_error_body)
                        )
                        TextButton(onClick = store::retryRoot) {
                            ButtonLabel(stringResource(R.string.setup_root_retry))
                        }
                    }
                }

                AnimatedContent(
                    targetState = transport,
                    transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(120))) },
                    label = "transportCards",
                ) { t ->
                    Column {
                        if (t != Transport.ADB) ShizukuCard(store, shizukuState)
                        if (t == Transport.ADB) AdbCard(ctx)
                        if (t == Transport.AUTO) {
                            Column(Modifier.padding(horizontal = Gutter)) {
                                Disclosure(stringResource(Transport.ADB.labelRes)) {
                                    Caption(stringResource(R.string.setup_transport_auto_note))
                                    AdbCard(ctx)
                                }
                            }
                        }
                    }
                }
            }

            PixelCard {
                ToggleRow(stringResource(R.string.shizuku_recovery_setting), notifyShizukuLoss) { enable ->
                    if (enable && ctx.checkSelfPermission(notificationPermission) != PackageManager.PERMISSION_GRANTED) {
                        requestRecoveryPermission.launch(notificationPermission)
                    } else {
                        store.setNotifyShizukuLoss(enable)
                    }
                }
                Caption(stringResource(R.string.shizuku_recovery_help))
            }

            PixelCard {
                SectionTitle(
                    stringResource(R.string.setup_notif_title),
                    trailing = {
                        LivePill(
                            stringResource(
                                if (notifAccess) R.string.setup_state_granted else R.string.setup_state_needed
                            ),
                            notifAccess,
                        )
                    },
                )
                Caption(stringResource(R.string.setup_notif_body))
                FilledTonalButton(
                    onClick = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                ) { ButtonLabel(stringResource(R.string.setup_open_notif_access)) }
                // The chat picker's convenience comes from a list of real contact names held on the device,
                // so there has to be a way to be rid of it without uninstalling. Rules keep their own copy of
                // the name they match on, so clearing this list leaves working rules working.
                Caption(
                    if (conversations.isEmpty()) {
                        stringResource(R.string.setup_chats_none)
                    } else {
                        stringResource(R.string.setup_chats_remembered, conversations.size)
                    }
                )
                if (conversations.isNotEmpty()) {
                    TextButton(onClick = { forgetting = true }) {
                        ButtonLabel(stringResource(R.string.setup_forget_chats_button))
                    }
                }
            }

            PixelCard {
                SectionTitle(
                    stringResource(R.string.setup_usage_title),
                    trailing = {
                        LivePill(
                            stringResource(
                                if (usageAccess) R.string.setup_state_granted else R.string.setup_state_optional
                            ),
                            usageAccess,
                        )
                    },
                )
                Caption(stringResource(R.string.setup_usage_body))
                FilledTonalButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) {
                    ButtonLabel(stringResource(R.string.setup_open_usage_access))
                }
            }
        }
        SettingsCategory(R.string.more_options, Icons.Rounded.Settings) {
            PixelCard {
                SectionTitle(stringResource(R.string.setup_priority_title))
                InfoText(stringResource(R.string.setup_priority_body))
                PixelSlider(
                    stringResource(R.string.setup_priority_label),
                    priority.toFloat(),
                    -10f..10f,
                    { store.setPriority(it.toInt()) },
                ) { it.toInt().toString() }
            }
        }
        SettingsCategory(R.string.setup_category_troubleshooting, Icons.Rounded.BugReport) {
            PixelCard {
                Connection(store)
                if (rendererConnected) {
                    Caption(stringResource(R.string.live_renderer_pid, status.pid,
                        stringResource(if (status.sessionOpen) R.string.live_session_open else R.string.live_session_closed)))
                    Caption(stringResource(R.string.live_safety_countdown, status.ambientRemainingMs / 1000, status.dutyPct))
                }
                DiagnosticTests(store)
            }
            PixelCard {
                SectionTitle(stringResource(R.string.setup_test_title))
                Caption(stringResource(R.string.setup_test_body))
                selfTestWarning?.let { Caption(it) }
                androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                    FilledTonalButton(
                        onClick = {
                            if (ctx.checkSelfPermission(notificationPermission) != PackageManager.PERMISSION_GRANTED) {
                                requestTestPermission.launch(notificationPermission)
                            } else postSelfTest()
                        },
                        enabled = selfTestCountdown == 0,
                    ) {
                        ButtonLabel(stringResource(R.string.setup_test_button))
                    }
                    TextButton(
                        onClick = {
                            // State changes synchronously, so a second queued tap cannot launch another job
                            // before Compose has redrawn the disabled button.
                            if (selfTestCountdown != 0) return@TextButton
                            if (ctx.checkSelfPermission(notificationPermission) != PackageManager.PERMISSION_GRANTED) {
                                requestTestPermission.launch(notificationPermission)
                                return@TextButton
                            }
                            val warning = testWarning(true)
                            selfTestWarning = warning
                            if (warning != null) {
                                Toast.makeText(ctx.applicationContext, warning, Toast.LENGTH_LONG).show()
                                return@TextButton
                            }
                            selfTestCountdown = 5
                            setupScope.launch {
                                try {
                                    for (remaining in 5 downTo 1) {
                                        selfTestCountdown = remaining
                                        delay(1_000)
                                    }
                                    postSelfTest()
                                } finally {
                                    selfTestCountdown = 0
                                }
                            }
                        },
                        enabled = selfTestCountdown == 0,
                    ) {
                        ButtonLabel(
                            if (selfTestCountdown > 0) {
                                stringResource(R.string.setup_test_countdown, selfTestCountdown)
                            } else {
                                stringResource(R.string.setup_test_delay_button)
                            }
                        )
                    }
                }
            }

            PixelCard(tone = 2) {
                SectionTitle(stringResource(R.string.setup_led_diagnostics_title))
                FilledTonalButton(
                    onClick = {
                        setupScope.launch {
                            val lifecycle = store.lifecycleDiagnostics()
                            val root = store.root.diagnostics()
                            val gates = store.gateDiagnostics(hasNotificationAccess(ctx))
                            val shizuku = withContext(Dispatchers.IO) { store.shizuku.diagnostics() }
                            val payload = withContext(Dispatchers.IO) {
                                val snapshot = store.freshRendererStatusSnapshot()
                                RendererDiagnostics.format(
                                    status = snapshot.status,
                                    selectedTransport = snapshot.selectedTransport,
                                    activeTransport = snapshot.activeTransport,
                                    appVersionName = BuildConfig.VERSION_NAME,
                                    appVersionCode = BuildConfig.VERSION_CODE.toLong(),
                                    deviceModel = Build.MODEL,
                                    buildId = Build.ID,
                                    sdkInt = Build.VERSION.SDK_INT,
                                    capturedAtEpochMs = snapshot.capturedAtEpochMs,
                                    root = root,
                                    lifecycle = lifecycle,
                                    shizuku = shizuku,
                                    gates = gates,
                                )
                            }
                            copy(ctx, payload, R.string.setup_led_diagnostics_copied)
                        }
                    },
                ) {
                    ButtonLabel(stringResource(R.string.setup_led_diagnostics_copy))
                }
                Caption(stringResource(R.string.setup_led_cleanup_retry_body))
                if (!status.alive || status.rendererStale) {
                    Caption(stringResource(R.string.setup_led_cleanup_renderer_unavailable))
                }
                FilledTonalButton(
                    onClick = { store.retryLedCleanup() },
                    enabled = store.isLedCleanupRetryEnabled(
                        masterEnabled = masterEnabled,
                        status = status,
                        requestPending = manualCleanupPending,
                    ),
                ) {
                    ButtonLabel(
                        stringResource(
                            if (manualCleanupInProgress) R.string.setup_led_cleanup_retry_pending
                            else R.string.setup_led_cleanup_retry,
                        )
                    )
                }
            }
        }
        SettingsCategory(R.string.about_app, Icons.Rounded.Info, BuildConfig.VERSION_NAME) {
            PixelCard(tone = 0) {
                SectionTitle(stringResource(R.string.app_name))
                Caption(stringResource(R.string.setup_version, BuildConfig.VERSION_NAME))
                Caption(stringResource(R.string.setup_attribution))
                AboutActions()
            }
        }
    } else {
        SettingsCategory(R.string.setup_category_lighting, Icons.Rounded.Smartphone,
            glowSuppression?.let { stringResource(it.shortRes) }) {
            PixelCard {
                SectionTitle(
                    stringResource(R.string.setup_glow_conditions_title),
                    trailing = {
                        glowSuppression?.let { LivePill(stringResource(it.shortRes), ok = false) }
                    },
                )
                ToggleRow(stringResource(R.string.setup_screen_off_only), screenOffOnly) {
                    store.setScreenOffOnly(it)
                }
                ToggleRow(
                    label = stringResource(R.string.setup_face_down_only),
                    checked = faceDownOnly,
                    // A restored setting still has to be switchable off on hardware without this sensor.
                    enabled = faceDownSensorAvailable || faceDownOnly,
                ) { wanted ->
                    when {
                        !wanted -> store.setFaceDownOnly(false)
                        faceDownNoticeAccepted -> store.setFaceDownOnly(true)
                        else -> confirmingFaceDown = true
                    }
                }
                Caption(stringResource(R.string.face_down_caution))
                if (!faceDownSensorAvailable) {
                    Caption(stringResource(R.string.face_down_no_sensor))
                } else if (faceDownOnly) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Caption(stringResource(R.string.face_down_status_label))
                        LivePill(
                            text = stringResource(
                                when (faceDownState) {
                                    FaceDownState.INACTIVE -> R.string.face_down_state_inactive
                                    FaceDownState.STARTING -> R.string.face_down_state_starting
                                    FaceDownState.CHECKING -> R.string.face_down_state_checking
                                    FaceDownState.FACE_DOWN -> R.string.face_down_state_face_down
                                    FaceDownState.NOT_FACE_DOWN -> R.string.face_down_state_not_face_down
                                    FaceDownState.UNAVAILABLE -> R.string.face_down_state_unavailable
                                    FaceDownState.STALE -> R.string.face_down_state_stale
                                    FaceDownState.START_FAILED -> R.string.face_down_state_start_failed
                                }
                            ),
                            ok = faceDownState == FaceDownState.FACE_DOWN,
                        )
                    }
                }
            }

        }
        SettingsCategory(R.string.setup_auto_off_title, Icons.Rounded.Timer, formatDuration(timeoutMs)) {
            PixelCard(tone = 2) {
                SectionTitle(
                    stringResource(R.string.setup_auto_off_title),
                    trailing = { Caption(formatDuration(timeoutMs)) },
                )
                Caption(stringResource(R.string.setup_auto_off_protection))
                GatedDurationSlider(
                    label = stringResource(R.string.setup_stay_on_for),
                    valueMs = timeoutMs,
                    minMs = 5_000,
                    safeMaxMs = Limits.WARN_ABOVE_MS,
                    extendedMaxMs = Limits.AMBIENT_MAX_MS,
                    unlockLabel = stringResource(R.string.setup_allow_five_minutes),
                    warnFirst = stringResource(R.string.setup_warn_long_title) to
                        stringResource(R.string.setup_warn_long_body),
                    warnSecond = stringResource(R.string.setup_warn_long_confirm_title) to
                        stringResource(R.string.setup_warn_long_confirm_body),
                    onChange = { store.setAmbientTimeoutMs(it) },
                )
            }

        }
        SettingsCategory(R.string.suppression_quiet_hours, Icons.Rounded.Schedule,
            when {
                !quietEnabled -> stringResource(R.string.pattern_off)
                quietByDay -> stringResource(R.string.setup_quiet_by_day)
                else -> clock(quietStart) + " – " + clock(quietEnd)
            }) {
            PixelCard {
                ToggleRow(stringResource(R.string.suppression_quiet_hours), quietEnabled) {
                    store.setQuietHours(it)
                }
                if (quietEnabled) {
                    ToggleRow(stringResource(R.string.setup_quiet_by_day), quietByDay, onChange = store::setQuietByDay)
                    if (quietByDay) {
                        Caption(stringResource(R.string.setup_quiet_by_day_note))
                        val dayNames = java.text.DateFormatSymbols.getInstance().weekdays
                        quietDays.forEachIndexed { day, window ->
                            val calendarDay = (day + 1) % 7 + 1
                            ToggleRow(dayNames[calendarDay], window.enabled) {
                                store.setQuietDay(day, window.copy(enabled = it))
                            }
                            if (window.enabled) {
                                androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                                    FilledTonalButton(
                                        onClick = { pickTime(ctx, window.startMin) { store.setQuietDay(day, window.copy(startMin = it)) } },
                                    ) { ButtonLabel(stringResource(R.string.setup_quiet_from, clock(window.startMin))) }
                                    FilledTonalButton(
                                        onClick = { pickTime(ctx, window.endMin) { store.setQuietDay(day, window.copy(endMin = it)) } },
                                    ) { ButtonLabel(stringResource(R.string.setup_quiet_until, clock(window.endMin))) }
                                }
                            }
                        }
                    } else {
                        androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                            FilledTonalButton(
                                onClick = { pickTime(ctx, quietStart) { store.setQuietHours(true, startMin = it) } },
                            ) { ButtonLabel(stringResource(R.string.setup_quiet_from, clock(quietStart))) }
                            FilledTonalButton(
                                onClick = { pickTime(ctx, quietEnd) { store.setQuietHours(true, endMin = it) } },
                            ) { ButtonLabel(stringResource(R.string.setup_quiet_until, clock(quietEnd))) }
                        }
                    }
                    ToggleRow(stringResource(R.string.setup_quiet_dim), quietDim) { store.setQuietDim(it) }
                    if (quietDim) {
                        PixelSlider(
                            stringResource(R.string.setup_dim_to),
                            quietDimPct.toFloat(),
                            2f..40f,
                            { store.setQuietDim(true, it.toInt()) },
                        ) { stringResource(R.string.setup_percent, it.toInt()) }
                    }
                }
            }
        }
        PixelCard {
            ToggleRow(stringResource(R.string.setup_respect_dnd), respectDnd, onChange = store::setRespectDnd)
        }
        SettingsCategory(R.string.battery_settings, Icons.Rounded.BatteryChargingFull,
            pauseSuppression?.let { stringResource(it.shortRes) }) {
            PixelCard {
                ToggleRow(stringResource(R.string.setup_pause_saver), saverGuard) { store.setSaverGuard(it) }
                ToggleRow(stringResource(R.string.setup_pause_low_battery), batteryGuard) {
                    store.setBatteryGuard(it)
                }
                if (batteryGuard) {
                    PixelSlider(
                        stringResource(R.string.setup_pause_below),
                        batteryMinPct.toFloat(),
                        Limits.BATTERY_MIN_PCT.toFloat()..Limits.BATTERY_MAX_PCT.toFloat(),
                        { store.setBatteryGuard(true, it.toInt()) },
                    ) { stringResource(R.string.setup_percent, it.toInt()) }
                    Caption(stringResource(R.string.setup_battery_note))
                }
            }
        }
        SettingsCategory(R.string.device_signals_title, Icons.Rounded.Notifications) {
            DeviceSignalsSection(store, showTitle = false)
        }
        SettingsCategory(R.string.privacy_section_title, Icons.Rounded.PrivacyTip) {
            AppRulesScreen(store, privacyOnly = true)
        }
    }
    if (confirmingFaceDown) {
        FaceDownConsentDialog(
            onAccepted = {
                store.acceptFaceDownNotice()
                store.setFaceDownOnly(true)
                confirmingFaceDown = false
            },
            onDismiss = { confirmingFaceDown = false },
        )
    }

    if (forgetting) {
        AlertDialog(
            onDismissRequest = { forgetting = false },
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text(stringResource(R.string.setup_forget_chats_title)) },
            text = {
                Text(
                    stringResource(R.string.setup_forget_chats_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        store.forgetConversations()
                        forgetting = false
                    },
                ) { ButtonLabel(stringResource(R.string.setup_forget_chats_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { forgetting = false }) {
                    ButtonLabel(stringResource(R.string.setup_forget_chats_dismiss))
                }
            },
        )
    }
}

@Composable
internal fun ShizukuCard(store: Store, state: ShizukuBackend.State) {
    val ctx = LocalContext.current
    PixelCard {
        // The card is named after the transport it is about, so it uses that same name.
        SectionTitle(
            stringResource(R.string.transport_shizuku),
            trailing = {
                val pill = when (state) {
                    ShizukuBackend.State.CONNECTED -> R.string.shizuku_state_connected
                    ShizukuBackend.State.CONNECTING -> R.string.shizuku_state_connecting
                    ShizukuBackend.State.NEEDS_PERMISSION -> R.string.shizuku_state_needs_permission
                    ShizukuBackend.State.NOT_RUNNING -> R.string.shizuku_state_not_running
                    ShizukuBackend.State.NOT_INSTALLED -> R.string.shizuku_state_not_installed
                    ShizukuBackend.State.FAILED -> R.string.shizuku_state_failed
                }
                LivePill(stringResource(pill), state == ShizukuBackend.State.CONNECTED)
            },
        )

        if (state == ShizukuBackend.State.NOT_RUNNING) Caption(stringResource(R.string.shizuku_reattach_note))

        AnimatedContent(
            targetState = state,
            transitionSpec = { fadeIn(tween(160)).togetherWith(fadeOut(tween(100))) },
            label = "shizukuState",
        ) { s ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (s) {
                    ShizukuBackend.State.NOT_INSTALLED -> {
                        Caption(stringResource(R.string.shizuku_not_installed_body))
                        Button(onClick = { openShizukuListing(ctx) }) {
                            ButtonLabel(stringResource(R.string.shizuku_get))
                        }
                    }

                    ShizukuBackend.State.NOT_RUNNING -> {
                        Caption(stringResource(R.string.shizuku_not_running_body))
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                            Button(onClick = { openShizuku(ctx) }) {
                                ButtonLabel(stringResource(R.string.shizuku_open))
                            }
                            TextButton(onClick = { store.shizuku.refresh() }) {
                                ButtonLabel(stringResource(R.string.shizuku_check_again))
                            }
                        }
                        TextButton(onClick = { restartApp(ctx) }) {
                            ButtonLabel(stringResource(R.string.shizuku_restart_app))
                        }
                    }

                    ShizukuBackend.State.NEEDS_PERMISSION -> {
                        Button(onClick = { store.shizuku.requestPermission() }) {
                            ButtonLabel(stringResource(R.string.shizuku_request_access))
                        }
                    }

                    ShizukuBackend.State.CONNECTED -> {
                        TextButton(onClick = { store.disconnectShizuku() }) {
                            ButtonLabel(stringResource(R.string.shizuku_disconnect))
                        }
                    }

                    else -> {
                        // Two kinds of failure text: the ones HiLight diagnoses itself, which are
                        // translated, and whatever the framework handed back, which is not ours to
                        // translate and is shown as it came.
                        Caption(
                            store.shizuku.errorRes()?.let { stringResource(it) }
                                ?: store.shizuku.errorText()
                                ?: stringResource(R.string.shizuku_unreachable)
                        )
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                            Button(onClick = { store.shizuku.refresh() }) {
                                ButtonLabel(stringResource(R.string.shizuku_retry))
                            }
                            TextButton(onClick = { openShizuku(ctx) }) {
                                ButtonLabel(stringResource(R.string.shizuku_open))
                            }
                        }
                        TextButton(onClick = { restartApp(ctx) }) {
                            ButtonLabel(stringResource(R.string.shizuku_restart_app))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdbCard(ctx: Context) {
    PixelCard {
        SectionTitle(stringResource(R.string.adb_title))
        Caption(stringResource(R.string.adb_body))
        Text(
            ADB_COMMAND,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                    MaterialTheme.shapes.medium,
                )
                .padding(14.dp),
        )
        Caption(stringResource(R.string.adb_shells_note))
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap)) {
            Button(onClick = { copy(ctx, ADB_COMMAND, R.string.adb_copied) }) {
                ButtonLabel(stringResource(R.string.adb_copy))
            }
            TextButton(onClick = { copy(ctx, ADB_COMMAND_CMD, R.string.adb_copied_cmd) }) {
                ButtonLabel(stringResource(R.string.adb_copy_cmd))
            }
        }
        Caption(stringResource(R.string.adb_verify_note))
        TextButton(onClick = { share(ctx, ADB_COMMAND) }) {
            ButtonLabel(stringResource(R.string.adb_send))
        }
    }
}

// The confirmation is a resource rather than a string because these run from a click, outside
// composition. "pixelight" is the clipboard's own label for the clip, not something a reader sees.
private fun copy(ctx: Context, text: String, @StringRes toast: Int) {
    ctx.getSystemService(ClipboardManager::class.java)
        ?.setPrimaryClip(ClipData.newPlainText("pixelight", text))
    Toast.makeText(ctx, toast, Toast.LENGTH_SHORT).show()
}

private fun share(ctx: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    ctx.startActivity(Intent.createChooser(send, ctx.getString(R.string.adb_share_title)))
}

private fun openShizuku(ctx: Context) {
    val launch = ctx.packageManager.getLaunchIntentForPackage(ShizukuBackend.SHIZUKU_PKG)
    if (launch != null) ctx.startActivity(launch) else openShizukuListing(ctx)
}

/**
 * Shizuku hands its binder to an app only when the app's process starts, and a manager that
 * restarted no longer accepts the old one. A fresh process is the one fix the app can't do by
 * itself, so this relaunches HiLight's task and ends the current process. The privileged renderer
 * runs in its own process and is rediscovered on start; no Shizuku renderer is bound in the states
 * that show this button.
 */
private fun restartApp(ctx: Context) {
    val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName) ?: return
    ctx.startActivity(Intent.makeRestartActivityTask(launch.component))
    exitProcess(0)
}

private fun openShizukuListing(ctx: Context) {
    val uri = Uri.parse("https://shizuku.rikka.app/")
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        .onFailure { Toast.makeText(ctx, R.string.setup_no_browser, Toast.LENGTH_SHORT).show() }
}

private fun postSelfTestNotification(ctx: Context) {
    val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
    // The channel id stays a literal — it is a key, not a label. The channel *name* is a label: it
    // appears in the system's own notification settings for this app.
    nm.createNotificationChannel(
        android.app.NotificationChannel(
            "pixelight_selftest",
            ctx.getString(R.string.setup_selftest_channel),
            android.app.NotificationManager.IMPORTANCE_DEFAULT,
        )
    )
    nm.notify(
        42,
        android.app.Notification.Builder(ctx, "pixelight_selftest")
            .setContentTitle(ctx.getString(R.string.setup_selftest_title))
            .setContentText(ctx.getString(R.string.setup_selftest_body))
            .setSmallIcon(R.drawable.pixelight_mono)
            .setAutoCancel(true)
            .build()
    )
}

/** minutes since midnight to a 24-hour clock string */
fun clock(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

private fun pickTime(ctx: Context, currentMinutes: Int, onPicked: (Int) -> Unit) {
    android.app.TimePickerDialog(
        ctx,
        { _, hour, minute -> onPicked(hour * 60 + minute) },
        currentMinutes / 60,
        currentMinutes % 60,
        android.text.format.DateFormat.is24HourFormat(ctx),
    ).show()
}

internal fun hasNotificationAccess(ctx: Context): Boolean =
    ctx.getSystemService(android.app.NotificationManager::class.java)
        .isNotificationListenerAccessGranted(android.content.ComponentName(ctx, NotificationTrigger::class.java))


@Composable
private fun SettingsCategory(
    titleRes: Int, icon: ImageVector, summary: String? = null,
    requested: Boolean = false, opened: () -> Unit = {}, content: @Composable () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(requested) {
        if (requested) { open = true; opened() }
    }
    val title = stringResource(titleRes)
    PanelRow(title, icon, summary) { open = true }
    if (open) FullPage(title, { open = false }) { PageBody { content() } }
}

@Composable
private fun DiagnosticTests(store: Store) {
    val launch = rememberPreviewLauncher(store)
    val status by store.status.collectAsStateWithLifecycle()
    val enabled by store.enabled.collectAsStateWithLifecycle()
    Disclosure(stringResource(R.string.live_tests_title)) {
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap)) {
            listOf(Pattern.RAINBOW to 0xffffff, Pattern.RANDOM to 0xffffff, Pattern.STROBE to 0xffffff,
                Pattern.COMET to 0x00e5ff, Pattern.PULSE to 0xff1744, Pattern.HEARTBEAT to 0xff1744,
                Pattern.BREATHE to 0x7c4dff, Pattern.WAVE to 0x00e676, Pattern.RADAR to 0x00e5ff
            ).forEach { (pattern, color) ->
                TextButton(onClick = { launch(pattern, color or 0xff000000.toInt(), 1200, 1f, 4_000) },
                    enabled = enabled && store.isRendererConnectedForUi(status)) {
                    Text(stringResource(pattern.labelRes))
                }
            }
        }
    }
}
