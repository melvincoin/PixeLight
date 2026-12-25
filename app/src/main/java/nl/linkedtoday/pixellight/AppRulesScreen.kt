package nl.linkedtoday.pixellight

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A rule's name as it should read now, rather than as it was stored.
 *
 * The catch-all rule has no app to be named after, so its label is written when the rule is created —
 * which means a rule made while the phone was in Japanese would keep its Japanese name after a switch
 * back to English, and the other way round. Resolving it at display time costs nothing and makes the
 * stored label irrelevant for the one rule whose label was never really data.
 */
@Composable
fun ruleLabel(rule: AppRule): String =
    if (rule.isCatchAll) stringResource(R.string.rules_any_app) else rule.label

data class InstalledApp(val pkg: String, val label: String, val info: ApplicationInfo?)

private data class RuleEditorState(val rule: AppRule, val isNew: Boolean)

private val ruleSaver = androidx.compose.runtime.saveable.Saver<AppRule, String>(
    save = { it.toPrefsJson().toString() },
    restore = { AppRule.fromJson(org.json.JSONObject(it)) },
)
internal val privacySaver = androidx.compose.runtime.saveable.Saver<PrivacyRule, String>(
    save = { it.toPrefsJson().toString() },
    restore = { PrivacyRule.fromJson(org.json.JSONObject(it)) },
)
private val editorSaver = androidx.compose.runtime.saveable.Saver<RuleEditorState?, String>(
    save = { it?.let { editor -> editor.rule.toPrefsJson().put("new", editor.isNew).toString() } },
    restore = { org.json.JSONObject(it).let { obj -> RuleEditorState(AppRule.fromJson(obj), obj.getBoolean("new")) } },
)

/** "Show X for app Y" rules, plus the per-chat rules nested under the app they belong to. */

private val appSaver = androidx.compose.runtime.saveable.Saver<InstalledApp?, String>(
    save = { it?.let { app -> app.pkg + "|" + app.label } },
    restore = { InstalledApp(it.substringBefore("|"), it.substringAfter("|"), null) },
)

@Composable
fun AppRulesScreen(store: Store, privacyOnly: Boolean = false, startNew: Boolean = false, started: () -> Unit = {}) {
    val studio = LocalStudio.current
    val ctx = LocalContext.current
    val resources = LocalResources.current
    val launchPreview = rememberPreviewLauncher(store)
    val rules by store.rules.collectAsStateWithLifecycle()
    val presets by store.presets.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var exportText by remember { mutableStateOf<String?>(null) }
    var confirmExport by remember { mutableStateOf(false) }
    var importedRules by remember { mutableStateOf<List<AppRule>?>(null) }
    var backupMessage by remember { mutableStateOf<String?>(null) }
    val exportRules = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val snapshot = exportText
        exportText = null
        if (uri != null && snapshot != null) scope.launch {
            backupMessage = runCatching {
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(snapshot.toByteArray(Charsets.UTF_8)) }
                        ?: error("Could not open the selected file")
                }
                resources.getString(R.string.rules_backup_exported)
            }.getOrElse { resources.getString(R.string.rules_backup_failed) }
        }
    }
    val importRules = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readNBytes(RuleBackup.MAX_BYTES + 1) }
                        ?: error("Could not open the selected file")
                    require(bytes.size <= RuleBackup.MAX_BYTES)
                    RuleBackup.decode(bytes.toString(Charsets.UTF_8))
                }
            }.onSuccess { importedRules = it }
                .onFailure { backupMessage = resources.getString(R.string.rules_backup_failed) }
        }
    }

    val privacyRules by store.privacyRules.collectAsStateWithLifecycle()
    val conversations by store.conversations.collectAsStateWithLifecycle()
    val lastMatch by store.lastMatch.collectAsStateWithLifecycle()
    val faceDownNoticeAccepted by store.faceDownNoticeAccepted.collectAsStateWithLifecycle()
    val faceDownState by store.faceDownState.collectAsStateWithLifecycle()
    val faceDownSensorAvailable = remember(ctx) { ForegroundWatcher.hasFaceDownSensor(ctx) }
    var picking by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startNew) {
        if (startNew) { picking = true; started() }
    }
    var scoping by rememberSaveable(stateSaver = appSaver) { mutableStateOf<InstalledApp?>(null) }
    var pickingChatIn by rememberSaveable(stateSaver = appSaver) { mutableStateOf<InstalledApp?>(null) }
    var editing by rememberSaveable(stateSaver = editorSaver) { mutableStateOf<RuleEditorState?>(null) }
    var copyingFrom by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.Saver<AppRule?, String>(
        save = { it?.toPrefsJson()?.toString() }, restore = { AppRule.fromJson(org.json.JSONObject(it)) },
    )) { mutableStateOf<AppRule?>(null) }
    var editingPrivacy by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.Saver<PrivacyRule?, String>(
        save = { it?.toPrefsJson()?.toString() }, restore = { PrivacyRule.fromJson(org.json.JSONObject(it)) },
    )) { mutableStateOf<PrivacyRule?>(null) }
    var choosingPrivacyActivity by rememberSaveable { mutableStateOf(false) }
    var privacyPrefilledApp by rememberSaveable(stateSaver = appSaver) { mutableStateOf<InstalledApp?>(null) }
    var pickingPrivacyAppFor by rememberSaveable { mutableStateOf<PrivacyActivity?>(null) }
    val learnedPackages = remember(conversations) {
        conversations.mapTo(mutableSetOf()) { it.pkg }
    }

    val startWholeAppRule: (InstalledApp) -> Unit = { app ->
        val draft = nextWholeAppRule(app.pkg, app.label, rules)
        if (draft == null) {
            Toast.makeText(ctx, R.string.rules_both_triggers_exist, Toast.LENGTH_SHORT).show()
        } else {
            editing = RuleEditorState(draft.copy(speedMs = studio.defaults.speedMs, brightness = studio.defaults.brightness, durationMs = studio.duration), isNew = true)
        }
    }


    if (!privacyOnly) RulesList(
        rules, lastMatch,
        edit = { editing = RuleEditorState(it, false) },
        duplicate = { editing = RuleEditorState(it.copy(stableId = java.util.UUID.randomUUID().toString()), true) },
        toggle = { store.upsertRule(it.copy(enabled = !it.enabled)) },
        test = { rule ->
            scope.launch {
                val color = if (rule.useAppColor) AppColor.colorFor(ctx, rule.pkg) ?: rule.color else rule.color
                launchPreview(rule.pattern, color, rule.speedMs, rule.brightness, rule.durationMs, rule.effectiveLook(color))
            }
        },
        move = store::moveRule, delete = store::removeRule,
        export = { confirmExport = true },
        onImport = { importRules.launch(arrayOf("application/json", "text/plain")) },
    )
    if (confirmExport) AlertDialog(
        onDismissRequest = { confirmExport = false },
        title = { Text(stringResource(R.string.rules_export)) },
        text = { Text(stringResource(R.string.rules_backup_privacy)) },
        confirmButton = { TextButton(onClick = {
            confirmExport = false
            runCatching { RuleBackup.encode(rules) }.onSuccess {
                exportText = it
                exportRules.launch("pixelight-rules.json")
            }.onFailure { backupMessage = resources.getString(R.string.rules_backup_failed) }
        }) { Text(stringResource(R.string.rules_export)) } },
        dismissButton = { TextButton(onClick = { confirmExport = false }) { Text(stringResource(R.string.common_cancel)) } },
    )
    importedRules?.let { imported -> AlertDialog(
        onDismissRequest = { importedRules = null },
        title = { Text(stringResource(R.string.rules_import)) },
        text = { Text(stringResource(R.string.rules_import_confirm, imported.size)) },
        confirmButton = { TextButton(onClick = {
            importedRules = null
            backupMessage = runCatching {
                val result = store.importRules(imported)
                resources.getString(R.string.rules_import_done, result.added, result.skipped)
            }.getOrElse { resources.getString(R.string.rules_backup_failed) }
        }) { Text(stringResource(R.string.rules_import)) } },
        dismissButton = { TextButton(onClick = { importedRules = null }) { Text(stringResource(R.string.common_cancel)) } },
    ) }
    backupMessage?.let { message -> AlertDialog(
        onDismissRequest = { backupMessage = null },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = { backupMessage = null }) { Text(stringResource(R.string.common_close)) } },
    ) }

    if (privacyOnly) PrivacyRulesSection(
        rules = privacyRules,
        onAdd = {
            privacyPrefilledApp = null
            choosingPrivacyActivity = true
        },
        onToggle = { store.upsertPrivacyRule(it.copy(enabled = !it.enabled), replacing = it) },
        onEdit = { editingPrivacy = it },
        onTest = { launchPreview(it.pattern, it.color, it.speedMs, it.brightness, it.lightMs) },
        onDelete = store::removePrivacyRule,
    )

    if (picking) {
        AppPickerDialog(
            alsoOffer = learnedPackages,
            onDismiss = { picking = false },
            onPick = { app ->
                picking = false
                if (app.pkg != AppRule.ANY_APP) scoping = app
                else startWholeAppRule(app)
            },
        )
    }

    scoping?.let { app ->
        RuleScopeDialog(
            appLabel = app.label,
            onDismiss = { scoping = null },
            onPick = { scope ->
                scoping = null
                when (scope) {
                    RuleScope.WHOLE_APP -> startWholeAppRule(app)
                    RuleScope.ONE_CHAT -> pickingChatIn = app
                }
            },
        )
    }

    pickingChatIn?.let { app ->
        ConversationPickerDialog(
            store = store,
            pkg = app.pkg,
            appLabel = app.label,
            onDismiss = { pickingChatIn = null },
            onPicked = { ref ->
                pickingChatIn = null
                // The label stays the app's own and the chat travels beside it: the card shows the
                // app as an overline above the chat, and the matcher needs the two kept apart.
                val fresh = AppRule(
                    pkg = app.pkg,
                    label = app.label,
                    conversationKey = ref.key,
                    conversationName = ref.name,
                    conversationIsGroup = ref.isGroup,
                )
                // A chat that already has a rule opens that rule instead of a blank one. Both share
                // an id, so saving the blank one would overwrite the colour already chosen for them.
                val stored = rules.firstOrNull { it.pkg == fresh.pkg && it.trigger == fresh.trigger && it.conversationKey == fresh.conversationKey && it.conversationName == fresh.conversationName }
                editing = RuleEditorState(stored ?: fresh.copy(stableId = java.util.UUID.randomUUID().toString()), isNew = stored == null)
            },
        )
    }

    editing?.let { editor ->
        val rule = editor.rule
        key(rule.id) { RuleEditorPage(
            store = store,
            rule = rule,
            isNew = editor.isNew,
            // The whole rule set travels into the editor because rule identity is derived from
            // fields the editor can change, so only the list can say whether the rule being saved
            // is about to land on top of a different one.
            existing = rules,
            presets = presets,
            learnedPackages = learnedPackages,
            chatIsGroup = rule.conversationIsGroup ||
                knownConversation(rule, conversations)?.isGroup == true,
            onDismiss = { editing = null },
            onSave = {
                // The rule being edited is handed over as well: changing the trigger moves it to a
                // different id, and without the old one the edit would leave a duplicate behind.
                store.upsertRule(it, replacing = rule)
                editing = null
            },
            onTest = {
                launchPreview(it.pattern, it.color, it.speedMs, it.brightness, it.durationMs, look = it.effectiveLook())
            },
            faceDownNoticeAccepted = faceDownNoticeAccepted,
            faceDownSensorAvailable = faceDownSensorAvailable,
            faceDownState = faceDownState,
            onAcceptFaceDownNotice = store::acceptFaceDownNotice,
            onCopy = if (editor.isNew) null else ({ draft -> copyingFrom = draft }),
            onAddPrivacy = { current ->
                privacyPrefilledApp = InstalledApp(current.pkg, current.label, null)
                choosingPrivacyActivity = true
            },
        ) }
    }

    copyingFrom?.let { source ->
        AppPickerDialog(
            alsoOffer = learnedPackages,
            excludePackage = source.pkg,
            onDismiss = { copyingFrom = null },
            onPick = { app ->
                copyingFrom = null
                editing = RuleEditorState(
                    copyWholeAppRule(source, app.pkg, app.label),
                    isNew = true,
                )
            },
        )
    }

    if (choosingPrivacyActivity) {
        PrivacyActivityPickerDialog(
            onDismiss = {
                choosingPrivacyActivity = false
                privacyPrefilledApp = null
            },
            onPick = { activity ->
                choosingPrivacyActivity = false
                val app = privacyPrefilledApp
                privacyPrefilledApp = null
                if (app == null) {
                    pickingPrivacyAppFor = activity
                } else {
                    val fresh = PrivacyRule.default(activity, app.pkg, app.label)
                    editingPrivacy = privacyRules.firstOrNull { it.id == fresh.id } ?: fresh
                }
            },
        )
    }

    pickingPrivacyAppFor?.let { activity ->
        AppPickerDialog(
            alsoOffer = learnedPackages,
            onDismiss = { pickingPrivacyAppFor = null },
            onPick = { app ->
                pickingPrivacyAppFor = null
                val fresh = PrivacyRule.default(activity, app.pkg, app.label)
                editingPrivacy = privacyRules.firstOrNull { it.id == fresh.id } ?: fresh
            },
        )
    }

    editingPrivacy?.let { rule ->
        PrivacyRuleEditorDialog(
            rule = rule,
            existing = privacyRules,
            onDismiss = { editingPrivacy = null },
            onSave = {
                store.upsertPrivacyRule(it, replacing = rule)
                editingPrivacy = null
            },
            onTest = {
                launchPreview(it.pattern, it.color, it.speedMs, it.brightness, it.lightMs)
            },
        )
    }
}

@Composable
fun AppPickerDialog(
    onDismiss: () -> Unit,
    onPick: (InstalledApp) -> Unit,
    /** Packages learned from named notifications, beyond those with a launcher activity. */
    alsoOffer: Set<String> = emptySet(),
    /** Used by Copy settings so the source cannot be selected as its own destination. */
    excludePackage: String? = null,
) {
    val ctx = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    val apps by produceState(initialValue = emptyList<InstalledApp>(), alsoOffer, excludePackage) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val launcherApps = pm.queryIntentActivities(launchable, 0)
                .mapNotNull { ri ->
                    val ai = ri.activityInfo?.applicationInfo ?: return@mapNotNull null
                    InstalledApp(ai.packageName, pm.getApplicationLabel(ai).toString(), ai)
                }
            val launcherPackages = launcherApps.mapTo(mutableSetOf()) { it.pkg }
            val learnedOnly = (alsoOffer - launcherPackages).mapNotNull { pkg ->
                runCatching {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    InstalledApp(pkg, pm.getApplicationLabel(ai).toString(), ai)
                }.getOrNull()
            }
            (launcherApps + learnedOnly)
                .distinctBy { it.pkg }
                .filterNot { it.pkg == excludePackage }
                .sortedBy { it.label.lowercase() }
        }
    }

    // The catch-all is not an installed app, so its name is HiLight's own word for it rather than
    // something the package manager can be asked for — and it travels into the rule as the label.
    val anyAppLabel = stringResource(R.string.rules_any_app)

    FullPage(stringResource(R.string.rules_picker_title), onDismiss) {
        val focus = androidx.compose.ui.platform.LocalFocusManager.current
        Column(Modifier.fillMaxSize().padding(horizontal = Gutter)) {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.rules_picker_search)) },
                shape = MaterialTheme.shapes.medium, singleLine = true)
            val shown = apps.filter { it.label.contains(query, true) || it.pkg.contains(query, true) }
            LazyColumn(Modifier.weight(1f)) {
                    if (excludePackage != AppRule.ANY_APP && anyAppLabel.contains(query, true)) {
                        item(key = AppRule.ANY_APP) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focus.clearFocus()
                                        onPick(InstalledApp(AppRule.ANY_APP, anyAppLabel, null))
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Apps, contentDescription = null)
                                }
                                Column {
                                    Text(anyAppLabel, style = MaterialTheme.typography.bodyLarge)
                                    Caption(stringResource(R.string.rules_any_app_caption))
                                }
                            }
                        }
                    }
                    items(shown, key = { it.pkg }) { app ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { focus.clearFocus(); onPick(app) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            AppIcon(app)
                            Text(app.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
        }
    }
}

@Composable
internal fun AppIcon(app: InstalledApp) {
    val ctx = LocalContext.current
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, app.pkg) {
        val info = app.info
        value = withContext(Dispatchers.IO) {
            runCatching {
                (if (info == null) ctx.packageManager.getApplicationIcon(app.pkg) else ctx.packageManager.getApplicationIcon(info)).toBitmap(80, 80).asImageBitmap()
            }.getOrNull()
        }
    }
    Box(Modifier.size(32.dp)) {
        if (bmp == null) Icon(Icons.Rounded.Apps, null, Modifier.size(32.dp))
        bmp?.let { Image(it, contentDescription = null, modifier = Modifier.size(32.dp)) }
    }
}

@Composable
private fun RuleEditorPage(
    store: Store,
    rule: AppRule,
    isNew: Boolean,
    existing: List<AppRule>,
    presets: List<Preset>,
    learnedPackages: Set<String>,
    chatIsGroup: Boolean,
    onDismiss: () -> Unit,
    onSave: (AppRule) -> Unit,
    onTest: (AppRule) -> Unit,
    faceDownNoticeAccepted: Boolean,
    faceDownSensorAvailable: Boolean,
    faceDownState: FaceDownState,
    onAcceptFaceDownNotice: () -> Unit,
    onCopy: ((AppRule) -> Unit)?,
    onAddPrivacy: (AppRule) -> Unit,
) {
    var r by rememberSaveable(rule.id, stateSaver = ruleSaver) { mutableStateOf(rule) }
    var confirmingFaceDown by remember { mutableStateOf(false) }
    var pickingExcludedApp by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    var iconColor by remember(r.pkg) { mutableStateOf<Int?>(null) }
    LaunchedEffect(r.pkg, r.useAppColor) {
        iconColor = if (r.useAppColor && !r.isCatchAll) AppColor.colorFor(ctx, r.pkg) else null
    }
    val previewRule = if (r.useAppColor) r.copy(color = iconColor ?: r.color) else r

    var pickingTarget by rememberSaveable { mutableStateOf(false) }
    var scopeTarget by rememberSaveable(stateSaver = appSaver) { mutableStateOf<InstalledApp?>(null) }
    var chatTarget by rememberSaveable(stateSaver = appSaver) { mutableStateOf<InstalledApp?>(null) }
    val replaces = replacesExistingRule(existing, r, rule, isNew)
    val advanced = r.ignoreSilent || r.repeatWhilePending || r.includeGroups || r.keyword.isNotBlank() ||
        r.onlyWhenScreenOff || r.onlyWhenFaceDown || r.excludedPackages.isNotEmpty()
    val triggerName = stringResource(if (r.trigger == Trigger.NOTIFICATION) R.string.rule_short_notify else R.string.rule_short_open)
    val look = previewRule.effectiveLook()
    val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 540
    FullPage(stringResource(if (isNew) R.string.rules_add else R.string.rule_edit),
        back = onDismiss, save = { onSave(r) }, dirty = isNew || rule != r,
        pinned = {
            if (!compact) Box(Modifier.padding(horizontal = Gutter)) { PreviewBand(look) }
        },
        bottom = {
            androidx.compose.material3.FilledTonalButton({ onTest(previewRule) },
                Modifier.padding(horizontal = Gutter, vertical = 4.dp).fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.test_short))
            }
        }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Gutter),
            verticalArrangement = Arrangement.spacedBy(Gap)) {
            if (compact) PreviewBand(look)
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { pickingTarget = true },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon(InstalledApp(r.pkg, r.label, null))
                Column(Modifier.weight(1f)) {
                    Text(r.conversationName?.takeIf { it.isNotBlank() } ?: ruleLabel(r), style = MaterialTheme.typography.titleMedium)
                    Caption(if (r.isConversationRule) ruleLabel(r) + " · " + triggerName else triggerName)
                }
                Icon(androidx.compose.material.icons.Icons.Rounded.Edit, stringResource(R.string.rule_target))
            }
            if (!r.isConversationRule) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                    Trigger.entries.forEach { trigger ->
                        Choice(stringResource(if (trigger == Trigger.NOTIFICATION) R.string.rule_short_notify else R.string.rule_short_open),
                            r.trigger == trigger) {
                            r = r.copy(trigger = trigger, useAppColor = trigger == Trigger.NOTIFICATION && r.useAppColor)
                        }
                    }
                }
            }
            if (replaces) Caption(stringResource(R.string.rules_replace_warning))
            EffectChooser(r.pattern, Pattern.entries.filter { it != Pattern.OFF && it != Pattern.CUSTOM },
                onSelect = { r = r.copy(pattern = it) }, look = look, presets = presets,
                onPreset = { r = r.withLook(it).copy(useAppColor = false) })
            if (r.pattern == Pattern.CUSTOM) Caption(stringResource(R.string.rules_custom_saved_look))
            else if (r.pattern != Pattern.RAINBOW && r.pattern != Pattern.RANDOM) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                    Choice(stringResource(R.string.fixed_color), !r.randomColor && !r.useAppColor) {
                        r = r.copy(randomColor = false, useAppColor = false)
                    }
                    if (r.trigger == Trigger.NOTIFICATION && !r.isCatchAll) {
                        Choice(stringResource(R.string.rules_app_color), r.useAppColor) {
                            r = r.copy(useAppColor = true, randomColor = false)
                        }
                    }
                    Choice(stringResource(R.string.rules_random_colour), r.randomColor) {
                        r = r.copy(randomColor = true, useAppColor = false)
                    }
                }
                if (!r.randomColor) {
                    if (r.pattern == Pattern.GRADIENT) GradientControl(look.color, look.secondColor) { first, second ->
                        r = r.withLook(look.copy(color = first, secondColor = second)).copy(useAppColor = false)
                    } else if (!r.useAppColor) ColorPicker(r.color, { r = r.copy(color = it) })
                }
            }
            androidx.compose.material3.HorizontalDivider()
            if (r.trigger == Trigger.NOTIFICATION) {
                GatedDurationSlider(
                    label = stringResource(R.string.rules_show_for),
                    valueMs = r.durationMs,
                    minMs = 2_000,
                    safeMaxMs = Limits.WARN_ABOVE_MS,
                    extendedMaxMs = Limits.RULE_MAX_MS,
                    unlockLabel = stringResource(R.string.rules_allow_one_minute),
                    warnFirst = stringResource(R.string.rules_duration_warn_first_title) to
                        stringResource(R.string.rules_duration_warn_first_body),
                    warnSecond = stringResource(R.string.rules_duration_warn_second_title) to
                        stringResource(R.string.rules_duration_warn_second_body),
                    onChange = { r = r.copy(durationMs = it) },
                )
            }
            if (r.pattern.usesSpeed) {
                PixelSlider(
                    stringResource(R.string.rules_time_per_cycle),
                    r.speedMs.toFloat(),
                    150f..5000f,
                    { r = r.copy(speedMs = it.toInt()) },
                    typeInSeconds = true,
                ) { formatDuration(it.toInt()) }
            }
            PixelSlider(
                stringResource(R.string.rules_brightness), r.brightness, 0.05f..1f,
                { r = r.copy(brightness = it) },
            ) { stringResource(R.string.common_percent, (it * 100).toInt()) }

            androidx.compose.material3.HorizontalDivider()
            Disclosure(stringResource(R.string.rule_advanced), advanced) {
                if (r.trigger == Trigger.NOTIFICATION) {
                    ToggleRow(stringResource(R.string.rules_ignore_silent), r.ignoreSilent) {
                        r = r.copy(ignoreSilent = it)
                    }
                    ToggleRow(stringResource(R.string.rules_repeat_pending), r.repeatWhilePending) {
                        r = r.copy(repeatWhilePending = it)
                    }
                    if (r.repeatWhilePending) {
                        Caption(stringResource(R.string.rules_repeat_sleep_hint))
                        SegmentedSelector(
                            options = listOf(1000, 2000, 3000), selected = r.safeRepeatPulseMs,
                            label = { formatDuration(it) },
                            onSelect = { r = r.copy(repeatPulseMs = it, repeatIntervalMs = r.repeatIntervalMs.coerceAtLeast(it * 5)) },
                        )
                        Caption(stringResource(R.string.rules_repeat_pulse_hint))
                        PixelSlider(
                            stringResource(R.string.rules_repeat_interval),
                            r.safeRepeatIntervalMs.toFloat(), (r.safeRepeatPulseMs * 5).toFloat()..60_000f,
                            { r = r.copy(repeatIntervalMs = it.toInt()) },
                            typeInSeconds = true,
                        ) { formatDuration(it.toInt()) }
                    }
                    if (r.isCatchAll) {
                        TextButton(onClick = { pickingExcludedApp = true }) {
                            ButtonLabel(stringResource(R.string.rules_exclude_app))
                        }
                        Caption(stringResource(R.string.rules_exclude_app_hint))
                        r.excludedPackages.sorted().forEach { pkg ->
                            val label = remember(pkg) {
                                runCatching {
                                    ctx.packageManager.getApplicationLabel(
                                        ctx.packageManager.getApplicationInfo(pkg, 0)
                                    ).toString()
                                }.getOrDefault(pkg)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(label, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    r = r.copy(excludedPackages = r.excludedPackages - pkg)
                                }) { ButtonLabel(stringResource(R.string.rules_remove_exclusion)) }
                            }
                        }
                    }
                    if (r.isConversationRule) {
                        if (r.conversationIsGroup || (chatIsGroup && r.conversationName == rule.conversationName && rule.pkg == r.pkg)) {
                            Caption(stringResource(R.string.rules_chat_is_group))
                        } else {
                            ToggleRow(
                                stringResource(R.string.rules_include_groups), r.includeGroups,
                            ) {
                                r = r.copy(includeGroups = it)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = r.keyword,
                        onValueChange = { r = r.copy(keyword = it) },
                        label = { Text(stringResource(R.string.rules_keyword_label)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ToggleRow(
                        stringResource(R.string.rules_only_screen_off), r.onlyWhenScreenOff,
                    ) {
                        r = r.copy(onlyWhenScreenOff = it)
                    }
                    ToggleRow(
                        label = stringResource(R.string.rules_only_face_down),
                        checked = r.onlyWhenFaceDown,
                        // Keep a restored/copied rule switchable off if this phone lacks the sensor.
                        enabled = faceDownSensorAvailable || r.onlyWhenFaceDown,
                    ) { wanted ->
                        when {
                            !wanted -> r = r.copy(onlyWhenFaceDown = false)
                            faceDownNoticeAccepted -> r = r.copy(onlyWhenFaceDown = true)
                            else -> confirmingFaceDown = true
                        }
                    }
                    Caption(stringResource(R.string.face_down_caution))
                    if (!faceDownSensorAvailable) {
                        Caption(stringResource(R.string.face_down_no_sensor))
                    } else if (r.onlyWhenFaceDown && !isNew) {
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
                                        FaceDownState.NOT_FACE_DOWN ->
                                            R.string.face_down_state_not_face_down
                                        FaceDownState.UNAVAILABLE ->
                                            R.string.face_down_state_unavailable
                                        FaceDownState.STALE -> R.string.face_down_state_stale
                                        FaceDownState.START_FAILED ->
                                            R.string.face_down_state_start_failed
                                    }
                                ),
                                ok = faceDownState == FaceDownState.FACE_DOWN,
                            )
                        }
                    }
                }

                if (r.isConversationRule) ConversationMatchNote(r, rule) { r = r.copy(conversationKey = null) }
                if (!r.isConversationRule && onCopy != null) TextButton({ onCopy(r) }) {
                    Text(stringResource(R.string.rules_copy_settings))
                }
                if (!r.isConversationRule && !r.isCatchAll) TextButton({ onAddPrivacy(r) }) {
                    Text(stringResource(R.string.privacy_add_for_app))
                }
                InfoText(stringResource(R.string.rules_priority_hint))
            }
        }
    }
    if (pickingTarget) AppPickerDialog(
        alsoOffer = learnedPackages, onDismiss = { pickingTarget = false },
        onPick = { target ->
            pickingTarget = false
            if (target.pkg == AppRule.ANY_APP) r = r.retarget(target.pkg, target.label)
            else scopeTarget = target
        },
    )
    scopeTarget?.let { target ->
        RuleScopeDialog(target.label, { scopeTarget = null }) {
            scopeTarget = null
            if (it == RuleScope.ONE_CHAT) chatTarget = target
            else r = r.retarget(target.pkg, target.label)
        }
    }
    chatTarget?.let { target ->
        ConversationPickerDialog(store, target.pkg, target.label, { chatTarget = null }) {
            r = r.retarget(target.pkg, target.label, it)
            chatTarget = null
        }
    }
    if (pickingExcludedApp) {
        AppPickerDialog(
            alsoOffer = learnedPackages + r.excludedPackages,
            excludePackage = AppRule.ANY_APP,
            onDismiss = { pickingExcludedApp = false },
            onPick = {
                r = r.copy(excludedPackages = r.excludedPackages + it.pkg)
                pickingExcludedApp = false
            },
        )
    }

    if (confirmingFaceDown) {
        FaceDownConsentDialog(
            onAccepted = {
                onAcceptFaceDownNotice()
                r = r.copy(onlyWhenFaceDown = true)
                confirmingFaceDown = false
            },
            onDismiss = { confirmingFaceDown = false },
        )
    }
}

/**
 * What a per-chat rule matches on, and the way out of a chat id that has gone stale.
 *
 * A stored chat id is the better matcher — it survives the contact being renamed — but it is not
 * permanent. Reinstalling the app, restoring a backup, or the OS regenerating a dynamic shortcut all
 * hand the same chat a new id, and the matcher then refuses the notification outright: a key on both
 * sides that differs means a genuinely different chat, which is the right call everywhere except
 * here. The rule goes on looking correct and never fires again, so there has to be a way to say
 * "learn it afresh" without deleting the rule and rebuilding its colour from scratch.
 *
 * [edited] is the rule as this dialog currently has it and [stored] the rule as saved, which is how
 * a cleared key can be reported as pending rather than as a rule that never had one.
 */
@Composable
private fun ConversationMatchNote(edited: AppRule, stored: AppRule, onForgetKey: () -> Unit) {
    val hasKey = !edited.conversationKey.isNullOrBlank()
    val keyDropped = !hasKey && !stored.conversationKey.isNullOrBlank()

    Caption(
        when {
            hasKey -> stringResource(R.string.rules_match_by_id)
            keyDropped -> stringResource(R.string.rules_match_id_dropped)
            else -> stringResource(R.string.rules_match_by_name, edited.label)
        }
    )

    /*
     * The key may only be dropped when a usable name is left behind.
     *
     * ConversationMatch.isMatchable on its own is not enough of a guard: it answers true for a rule
     * with neither key nor name, because such a rule is no longer a conversation rule at all. Saving
     * that would silently widen a colour meant for one person into one for every notification the app
     * posts, which is a far worse outcome than a stale id. So the rule must still be about a chat
     * after the key goes, and that chat's name must still survive normalisation.
     */
    if (hasKey) {
        val withoutKey = edited.copy(conversationKey = null)
        if (withoutKey.isConversationRule && ConversationMatch.isMatchable(withoutKey)) {
            TextButton(onClick = onForgetKey) {
                ButtonLabel(stringResource(R.string.rules_relearn_chat))
            }
        }
    }
}
