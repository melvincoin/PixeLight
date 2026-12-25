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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

@Composable
internal fun RulesList(
    rules: List<AppRule>,
    lastMatch: Map<String, Long>,
    edit: (AppRule) -> Unit,
    duplicate: (AppRule) -> Unit,
    toggle: (AppRule) -> Unit,
    test: (AppRule) -> Unit,
    move: (AppRule, Int) -> Unit,
    delete: (AppRule) -> Unit,
    export: () -> Unit,
    onImport: () -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var enabledOnly by rememberSaveable { mutableStateOf(false) }
    var trigger by rememberSaveable { mutableStateOf<Trigger?>(null) }
    val shown = remember(rules, search, enabledOnly, trigger) {
        visibleRules(rules, search, enabledOnly).filter { trigger == null || trigger == it.trigger }.groupBy { it.pkg }
    }
    val canMove = search.isBlank() && !enabledOnly && trigger == null
    val list = rememberLazyListState()
    LaunchedEffect(search, enabledOnly, trigger) {
        if (!canMove) list.scrollToItem(0)
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 20.dp)) {
            item("tools") {
                Row(Modifier.fillMaxWidth().padding(start = Gutter, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(search, { search = it }, Modifier.weight(1f), singleLine = true,
                        shape = CircleShape, placeholder = { Text(stringResource(R.string.rules_picker_search)) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = if (search.isBlank()) null else ({
                            IconButton({ search = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.common_close)) }
                        }))
                    var filtering by remember { mutableStateOf(false) }
                    Box {
                        IconButton({ filtering = true }) {
                            Icon(if (enabledOnly || trigger != null) Icons.Rounded.FilterAlt else Icons.Rounded.FilterList,
                                stringResource(R.string.filters))
                        }
                        DropdownMenu(filtering, { filtering = false }) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.enabled_only)) },
                                leadingIcon = { Checkbox(enabledOnly, null) },
                                onClick = { enabledOnly = !enabledOnly; filtering = false })
                            HorizontalDivider()
                            listOf(null, Trigger.NOTIFICATION, Trigger.FOREGROUND).forEach { value ->
                                DropdownMenuItem(text = { Text(stringResource(when (value) {
                                    Trigger.NOTIFICATION -> R.string.rules_trigger_notification
                                    Trigger.FOREGROUND -> R.string.rules_trigger_foreground
                                    else -> R.string.all_rules
                                })) }, leadingIcon = { RadioButton(value == trigger, null) },
                                    onClick = { trigger = value; filtering = false })
                            }
                        }
                    }
                    ActionMenu { close ->
                        MenuAction(R.string.rules_import, Icons.Rounded.FileOpen, close, onImport)
                        MenuAction(R.string.rules_export, Icons.Rounded.FileUpload, close, export)
                    }
                }
                if (enabledOnly || trigger != null) FlowRow(Modifier.padding(horizontal = Gutter)) {
                    if (enabledOnly) Choice(stringResource(R.string.enabled_only), true) { enabledOnly = false }
                    trigger?.let { Choice(stringResource(if (it == Trigger.FOREGROUND) R.string.rule_short_open
                        else R.string.rule_short_notify), true) { trigger = null } }
                }
                if (shown.isEmpty()) Column(Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.NotificationsNone, null, Modifier.size(44.dp), MaterialTheme.colorScheme.primary)
                    Text(stringResource(if (rules.isEmpty()) R.string.first_rule else R.string.no_match))
                }
            }
            shown.forEach { (pkg, group) ->
                item("app:$pkg") {
                    Row(Modifier.padding(start = 22.dp, top = 14.dp, bottom = 6.dp, end = Gutter),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap)) {
                        AppIcon(InstalledApp(pkg, ruleLabel(group.first()), null))
                        Text(ruleLabel(group.first()), Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Caption(group.size.toString())
                    }
                }
                itemsIndexed(group, key = { _, rule -> "rule:" + rule.id }) { index, rule ->
                    RuleItem(rule, lastMatch[rule.id],
                        edit = { edit(rule) }, toggle = { toggle(rule) }, test = { test(rule) },
                        duplicate = { duplicate(rule) }, delete = { delete(rule) },
                        up = canMove && index > 0, down = canMove && index < group.lastIndex,
                        move = { move(rule, it) })
                }
            }
        }
    }
}

@Composable
private fun RuleItem(
    rule: AppRule, matched: Long?, edit: () -> Unit, toggle: () -> Unit,
    test: () -> Unit, duplicate: () -> Unit, delete: () -> Unit,
    up: Boolean, down: Boolean, move: (Int) -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val iconColor by produceState<Int?>(null, rule.pkg, rule.useAppColor) {
        value = if (rule.useAppColor && !rule.isCatchAll) AppColor.colorFor(ctx, rule.pkg) else null
    }
    val name = rule.conversationName?.takeIf { it.isNotBlank() } ?: rule.keyword.ifBlank { ruleLabel(rule) }
    val effect = stringResource(rule.pattern.labelRes)
    val trigger = stringResource(if (rule.trigger == Trigger.NOTIFICATION) R.string.rule_short_notify else R.string.rule_short_open)
    val detail = if (rule.trigger == Trigger.NOTIFICATION) "$effect · $trigger · ${formatDuration(rule.durationMs)}"
        else "$effect · $trigger"
    var offset by remember { mutableFloatStateOf(0f) }
    val allowUp by rememberUpdatedState(up)
    val allowDown by rememberUpdatedState(down)
    val currentMove by rememberUpdatedState(move)
    val drag = if (!up && !down) Modifier else Modifier.pointerInput(rule.id) {
        detectDragGesturesAfterLongPress(onDragEnd = { offset = 0f }, onDragCancel = { offset = 0f }) { event, amount ->
            event.consume()
            offset += amount.y
            val h = size.height.toFloat()
            if (offset > h * .65f && allowDown) { currentMove(1); offset -= h }
            else if (offset < -h * .65f && allowUp) { currentMove(-1); offset += h }
            offset = offset.coerceIn(-h, h)
        }
    }
    Surface(onClick = edit, modifier = Modifier.padding(horizontal = Gutter, vertical = 2.dp)
        .then(drag).offset { IntOffset(0, offset.roundToInt()) },
        color = if (offset != 0f) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 9.dp, horizontal = 2.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Caption(detail)
                LedStrip(rule.pattern, rule.effectiveLook(iconColor ?: rule.color),
                    Modifier.widthIn(max = 158.dp), heightDp = 20, animate = false)
            }
            Switch(rule.enabled, { toggle() }, Modifier.semantics { contentDescription = name })
            ActionMenu { close ->
                MenuAction(R.string.test_short, Icons.Rounded.PlayArrow, close, test)
                MenuAction(R.string.duplicate, Icons.Rounded.ContentCopy, close, duplicate)
                if (up) MenuAction(R.string.rules_move_up, Icons.Rounded.ArrowUpward, close) { move(-1) }
                if (down) MenuAction(R.string.rules_move_down, Icons.Rounded.ArrowDownward, close) { move(1) }
                MenuAction(R.string.common_delete, Icons.Rounded.DeleteOutline, close) { confirm = true }
                if (rule.trigger == Trigger.NOTIFICATION) {
                    HorizontalDivider()
                    Caption(if (matched == null) stringResource(R.string.rules_not_matched_yet)
                        else stringResource(R.string.rules_last_matched, relativeAgo(matched)), Modifier.padding(Gutter))
                }
            }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.remove_rule)) }, text = { Text(name) },
        confirmButton = { TextButton({ confirm = false; delete() }) { Text(stringResource(R.string.common_delete)) } },
        dismissButton = { TextButton({ confirm = false }) { Text(stringResource(R.string.common_cancel)) } })
}
