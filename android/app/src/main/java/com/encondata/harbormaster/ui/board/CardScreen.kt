package com.encondata.harbormaster.ui.board

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.encondata.harbormaster.AppViewModel
import com.encondata.harbormaster.Screen
import com.encondata.harbormaster.data.CardDetail
import com.encondata.harbormaster.data.Perm
import com.encondata.harbormaster.data.Project
import com.encondata.harbormaster.data.projectEvents
import com.encondata.harbormaster.ui.CommentItem
import com.encondata.harbormaster.ui.Composer
import com.encondata.harbormaster.ui.Dot
import com.encondata.harbormaster.ui.Field
import com.encondata.harbormaster.ui.KeyText
import com.encondata.harbormaster.ui.LocalApi
import com.encondata.harbormaster.ui.LocalNotify
import com.encondata.harbormaster.ui.Loaded
import com.encondata.harbormaster.ui.Markdown
import com.encondata.harbormaster.ui.Pill
import com.encondata.harbormaster.ui.SectionTitle
import com.encondata.harbormaster.ui.columnColor
import com.encondata.harbormaster.ui.fieldText
import com.encondata.harbormaster.ui.formatDate
import com.encondata.harbormaster.ui.openInBrowser
import com.encondata.harbormaster.ui.priorityColor
import com.encondata.harbormaster.ui.relativeTime
import com.encondata.harbormaster.ui.rememberAction
import com.encondata.harbormaster.ui.rememberLoader

/** "SS-42" → "SS". */
fun projectKeyOf(cardKey: String) = cardKey.substringBeforeLast('-')

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardScreen(vm: AppViewModel, key: String) {
    val api = LocalApi.current
    val projectKey = projectKeyOf(key)
    val project = rememberLoader(projectKey) { api.project(projectKey) }
    val loader = rememberLoader(key) { api.card(key) }
    var editing by remember { mutableStateOf(false) }

    // Someone else changing this card (or Claude, through MCP) refreshes it here.
    LaunchedEffect(key, loader.data?.card?.id) {
        val id = loader.data?.card?.id ?: return@LaunchedEffect
        api.projectEvents(projectKey).collect { if (it.cardId == id) loader.reload() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(key) },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (project.data?.can(Perm.CARD_EDIT) == true && loader.data != null) {
                        IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, "Edit") }
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload(); project.reload() }, modifier = Modifier.padding(padding).fillMaxSize()) {
            Loaded(loader) { detail ->
                val p = project.data
                if (p == null) {
                    Loaded(project) {}
                } else {
                    CardBody(vm, p, detail, reload = { loader.reload() })
                }
            }
        }
    }

    val detail = loader.data
    val p = project.data
    if (editing && detail != null && p != null) {
        EditCardSheet(p, detail.card, onDismiss = { editing = false }) { editing = false; loader.reload() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardBody(vm: AppViewModel, project: Project, detail: CardDetail, reload: () -> Unit) {
    val api = LocalApi.current
    val notify = LocalNotify.current
    val act = rememberAction()
    val context = LocalContext.current
    val card = detail.card
    val extras = detail.extras
    val board = project.boards.firstOrNull { it.id == card.board_id }
    val column = board?.columns?.firstOrNull { it.id == card.column_id }
    var moving by remember { mutableStateOf(false) }
    var showAllHistory by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KeyText(card.key)
            board?.let { Text("  ·  ${it.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Text(card.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 6.dp))

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AssistChip(
                onClick = { if (project.can(Perm.CARD_MOVE)) moving = true },
                label = { Text(column?.name ?: card.column_name) },
                leadingIcon = { Dot(columnColor(column?.color ?: "", vm.darkTheme)) },
                trailingIcon = if (project.can(Perm.CARD_MOVE)) ({ Icon(Icons.Filled.ArrowDropDown, "Move") }) else null,
            )
            card.priority?.let { pr ->
                AssistChip(onClick = {}, label = { Text(pr.replaceFirstChar(Char::uppercase)) }, leadingIcon = { Dot(priorityColor(pr)) })
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Field("Area", card.area_name.orEmpty(), Modifier.weight(1f))
            Field("Assignee", card.assignee_name.orEmpty(), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Field("Due", formatDate(card.due_date), Modifier.weight(1f))
            Field("Estimate", card.estimate, Modifier.weight(1f))
        }
        if (card.tags.isNotEmpty()) {
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                card.tags.forEach { Pill(it) }
            }
        }

        // The board's own fields (e.g. "In V2", "Where it lives in V3").
        val defs = board?.field_defs.orEmpty().filter { fieldText(card.fields[it.key]).isNotBlank() }
        if (defs.isNotEmpty()) {
            SectionTitle("Details")
            defs.forEach { d ->
                val v = fieldText(card.fields[d.key])
                if (d.type == "longtext") {
                    Text(d.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    Markdown(v)
                } else {
                    Field(d.label, if (d.type == "date") formatDate(v) else v)
                }
            }
        }

        if (card.description.isNotBlank()) {
            SectionTitle("Description")
            Markdown(card.description)
        }

        extras.request?.let { r ->
            SectionTitle("From request")
            Text(
                "${r.key}  ${r.title}",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { vm.open(Screen.Request(r.key)) }.padding(vertical = 4.dp),
            )
        }

        if (extras.attachments.isNotEmpty()) {
            SectionTitle("Attachments")
            extras.attachments.forEach { a ->
                Row(
                    Modifier.fillMaxWidth().clickable { openInBrowser(context, api.url("/api/attachments/${a.id}")) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(a.filename, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    Text(sizeText(a.size_bytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        SectionTitle(if (extras.comments.isEmpty()) "Comments" else "Comments (${extras.comments.size})")
        extras.comments.forEach { c ->
            CommentItem(c.author_name, c.created_at, c.body)
            HorizontalDivider()
        }
        if (project.can(Perm.CARD_COMMENT)) {
            Spacer(Modifier.height(8.dp))
            Composer("Add a comment") { text, done ->
                act {
                    api.commentOnCard(card.key, text)
                    done()
                    reload()
                }
            }
        }

        if (extras.history.isNotEmpty()) {
            SectionTitle("History")
            val shown = if (showAllHistory) extras.history else extras.history.take(5)
            shown.forEach { h ->
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text(h.summary.ifBlank { h.action }, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        listOf(h.actor_name, viaText(h.via), relativeTime(h.at)).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (extras.history.size > 5 && !showAllHistory) {
                TextButton(onClick = { showAllHistory = true }) { Text("Show all ${extras.history.size}") }
            }
        }
        Spacer(Modifier.height(48.dp))
    }

    if (moving && board != null) {
        MoveSheet(card, board.columns, vm.darkTheme, onDismiss = { moving = false }) { col ->
            moving = false
            act {
                api.moveCard(card.key, col.id)
                notify("Moved to ${col.name}")
                reload()
            }
        }
    }
}

fun viaText(via: String) = when (via) {
    "mcp" -> "via Claude"
    "api" -> "via app or API"
    "import" -> "via sheet import"
    "system" -> "automatic"
    else -> ""
}

private fun sizeText(n: Long) = when {
    n < 1024 -> "$n B"
    n < 1024 * 1024 -> "%.1f KB".format(n / 1024.0)
    else -> "%.1f MB".format(n / 1048576.0)
}
