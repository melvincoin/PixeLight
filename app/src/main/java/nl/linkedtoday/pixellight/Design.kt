package nl.linkedtoday.pixellight

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal val Gutter = 16.dp
internal val Gap = 8.dp

/** Separate Android window with system back, IME insets and no root tab bar. */
@Composable
internal fun FullPage(
    title: String,
    back: () -> Unit,
    save: (() -> Unit)? = null,
    dirty: Boolean = false,
    pinned: @Composable () -> Unit = {},
    bottom: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val close = { if (dirty && save != null) confirm = true else back() }
    Dialog(onDismissRequest = close, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false,
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = close) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back_page))
                    }
                    Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    if (save != null) TextButton(onClick = save) { Text(stringResource(R.string.common_save)) }
                }
                Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().weight(1f)) {
                    pinned()
                    Column(Modifier.fillMaxWidth().weight(1f), content = content)
                    bottom()
                }
            }
        }
        if (confirm && save != null) AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.discard_question)) },
            text = { Text(stringResource(R.string.discard_body)) },
            confirmButton = { TextButton(onClick = save) { Text(stringResource(R.string.common_save)) } },
            dismissButton = { TextButton(onClick = back) { Text(stringResource(R.string.undo_edit)) } },
        )
    }
}

@Composable
internal fun PageBody(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = Gap),
        verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
}

@Composable
internal fun PanelRow(
    title: String, icon: ImageVector, subtitle: String? = null,
    end: ImageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
    onClick: () -> Unit,
) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 2.dp),
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.heightIn(min = 62.dp).padding(horizontal = Gutter, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (subtitle != null) Caption(subtitle)
            }
            Icon(end, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun Disclosure(title: String, changed: Boolean = false, body: @Composable () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val state = stringResource(if (expanded) R.string.setup_category_expanded else R.string.setup_category_collapsed)
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
        .semantics { stateDescription = state }
        .clickable(role = Role.Button) { expanded = !expanded },
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (changed && !expanded) Caption(stringResource(R.string.rule_changed))
        }
        Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
    }
    if (expanded) body()
}

@Composable
internal fun ActionMenu(content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton({ open = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.more_actions)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { content { open = false } }
    }
}

@Composable
internal fun MenuAction(label: Int, icon: ImageVector, close: () -> Unit, action: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label)) }, leadingIcon = { Icon(icon, null) },
        onClick = { close(); action() })
}

@Composable
internal fun Choice(label: String, checked: Boolean, action: () -> Unit) {
    FilterChip(selected = checked, onClick = action, label = { Text(label) },
        leadingIcon = if (checked) ({ Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) }) else null)
}

@Composable
internal fun PreviewBand(look: Ambient, height: Int = 42, animate: Boolean = true) {
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
        .background(Color(0xff11151d)).padding(horizontal = 6.dp)) {
        LedStrip(look.pattern, look, heightDp = height, animate = animate)
    }
}


@Composable
internal fun InfoText(text: String) {
    var show by rememberSaveable { mutableStateOf(false) }
    IconButton({ show = true }) { Icon(Icons.Rounded.Info, stringResource(R.string.more_info)) }
    if (show) AlertDialog(
        onDismissRequest = { show = false }, text = { Text(text) },
        confirmButton = { TextButton({ show = false }) { Text(stringResource(R.string.common_close)) } },
    )
}
