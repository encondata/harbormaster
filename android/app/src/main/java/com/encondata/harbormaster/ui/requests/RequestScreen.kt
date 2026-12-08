package com.encondata.harbormaster.ui.requests

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.encondata.harbormaster.AppViewModel
import com.encondata.harbormaster.Screen
import com.encondata.harbormaster.data.FeatureRequest
import com.encondata.harbormaster.data.Perm
import com.encondata.harbormaster.data.Project
import com.encondata.harbormaster.data.projectEvents
import com.encondata.harbormaster.ui.CommentItem
import com.encondata.harbormaster.ui.Composer
import com.encondata.harbormaster.ui.EmptyState
import com.encondata.harbormaster.ui.Field
import com.encondata.harbormaster.ui.KeyText
import com.encondata.harbormaster.ui.LocalApi
import com.encondata.harbormaster.ui.LocalNotify
import com.encondata.harbormaster.ui.Loaded
import com.encondata.harbormaster.ui.Markdown
import com.encondata.harbormaster.ui.Pill
import com.encondata.harbormaster.ui.SectionTitle
import com.encondata.harbormaster.ui.board.viaText
import com.encondata.harbormaster.ui.formatDate
import com.encondata.harbormaster.ui.relativeTime
import com.encondata.harbormaster.ui.rememberAction
import com.encondata.harbormaster.ui.rememberLoader

private val FILTERS = listOf("open" to "Open", "accepted" to "Accepted", "declined" to "Declined", "duplicate" to "Duplicate", "all" to "All")

@Composable
fun statusPill(status: String) {
    val (bg, fg) = when (status) {
        "new" -> Color(0xFFD3E6F5) to Color(0xFF01355D)
        "reviewing" -> Color(0xFFFFE9C2) to Color(0xFF6A4300)
        "accepted" -> Color(0xFFD5EEDD) to Color(0xFF1D5A33)
        "declined" -> Color(0xFFF9D6D7) to Color(0xFF7A1013)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Pill(status.replaceFirstChar(Char::uppercase), bg, fg)
}

/** The project's feature requests: filter by status, search, vote, and submit a new one. */
@Composable
fun RequestsTab(vm: AppViewModel, project: Project, tick: Int, modifier: Modifier) {
    val api = LocalApi.current
    val act = rememberAction()
    val notify = LocalNotify.current
    var status by rememberSaveable(project.key) { mutableStateOf("open") }
    var query by rememberSaveable(project.key) { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    val loader = rememberLoader(project.key, status, query) { api.requests(project.key, status, query.ifBlank { null }) }
    LaunchedEffect(tick) { if (tick > 0) loader.reload() }
    val canCreate = project.can(Perm.REQUEST_CREATE)

    Box(modifier) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FILTERS.forEach { (k, label) -> FilterChip(selected = status == k, onClick = { status = k }, label = { Text(label) }) }
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Search requests") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            )
            PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.fillMaxSize()) {
                Loaded(loader) { list ->
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (list.isEmpty()) item { EmptyState(if (status == "open") "No open requests." else "No requests here.") }
                        items(list, key = { it.id }) { r ->
                            RequestRow(r, canVote = canCreate, onClick = { vm.open(Screen.Request(r.key)) }) {
                                act { api.vote(r.key, !r.voted); loader.reload() }
                            }
                        }
                    }
                }
            }
        }
        if (canCreate) {
            FloatingActionButton(onClick = { adding = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "New request")
            }
        }
    }

    if (adding) {
        NewRequestDialog(project, onDismiss = { adding = false }) { title, description, area, forWhom ->
            adding = false
            act {
                val r = api.createRequest(project.key, title, description, area, forWhom)
                notify("Submitted ${r.key}")
                loader.reload()
            }
        }
    }
}

@Composable
private fun RequestRow(r: FeatureRequest, canVote: Boolean, onClick: () -> Unit, onVote: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            VoteButton(r.votes, r.voted, enabled = canVote, onVote)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KeyText(r.key)
                    Spacer(Modifier.width(8.dp))
                    statusPill(r.status)
                }
                Text(r.title, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    listOfNotNull(r.area_name, r.requested_by_name, relativeTime(r.created_at), r.comment_count.takeIf { it > 0 }?.let { "$it comments" }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun VoteButton(votes: Int, voted: Boolean, enabled: Boolean, onVote: () -> Unit) {
    val content: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = if (voted) "Remove vote" else "Vote")
            Text("$votes", fontWeight = FontWeight.SemiBold)
        }
    }
    if (voted) FilledTonalButton(onClick = onVote, enabled = enabled, contentPadding = PaddingValues(8.dp)) { content() }
    else OutlinedButton(onClick = onVote, enabled = enabled, contentPadding = PaddingValues(8.dp)) { content() }
}

@Composable
private fun NewRequestDialog(project: Project, onDismiss: () -> Unit, onSubmit: (String, String, String?, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var forWhom by remember { mutableStateOf("") }
    var area by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New feature request") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("What's needed") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it }, label = { Text("Details (markdown)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(forWhom, { forWhom = it }, label = { Text("Requested for (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (project.areas.isNotEmpty()) {
                    Box {
                        TextButton(onClick = { open = true }) {
                            Text("Area: ${project.areas.firstOrNull { it.id == area }?.name ?: "None"}")
                            Icon(Icons.Filled.ArrowDropDown, null)
                        }
                        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                            DropdownMenuItem(text = { Text("None") }, onClick = { area = null; open = false })
                            project.areas.forEach { a -> DropdownMenuItem(text = { Text(a.name) }, onClick = { area = a.id; open = false }) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = title.isNotBlank(), onClick = { onSubmit(title.trim(), description, area, forWhom.trim()) }) { Text("Submit") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestScreen(vm: AppViewModel, ref: String) {
    val api = LocalApi.current
    val act = rememberAction()
    // "SS-R4" → "SS"
    val projectKey = ref.substringBeforeLast("-R")
    val project = rememberLoader(projectKey) { api.project(projectKey) }
    val loader = rememberLoader(ref) { api.request(ref) }

    LaunchedEffect(ref) {
        api.projectEvents(projectKey).collect { if (it.type.startsWith("request")) loader.reload() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ref) },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.padding(padding).fillMaxSize()) {
            Loaded(loader) { detail ->
                val r = detail.request
                val canCreate = project.data?.can(Perm.REQUEST_CREATE) == true
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        KeyText(r.key)
                        Spacer(Modifier.width(8.dp))
                        statusPill(r.status)
                    }
                    Text(r.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VoteButton(r.votes, r.voted, enabled = canCreate) { act { api.vote(r.key, !r.voted); loader.reload() } }
                        Spacer(Modifier.width(12.dp))
                        Text(if (r.voted) "You voted for this" else "Vote if you need this too", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Field("Requested by", r.requested_by_name.orEmpty(), Modifier.weight(1f))
                        Field("For", r.requested_for, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth()) {
                        Field("Area", r.area_name.orEmpty(), Modifier.weight(1f))
                        Field("Submitted", formatDate(r.created_at), Modifier.weight(1f))
                    }
                    r.card_key?.let { key ->
                        SectionTitle("Accepted as")
                        Text(
                            "$key  ${r.card_title.orEmpty()}" + (r.card_column?.let { "  ($it)" } ?: ""),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { vm.open(Screen.Card(key)) }.padding(vertical = 4.dp),
                        )
                    }
                    r.duplicate_key?.let { key ->
                        SectionTitle("Duplicate of")
                        Text(
                            "$key  ${r.duplicate_title.orEmpty()}",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { vm.open(Screen.Request(key)) }.padding(vertical = 4.dp),
                        )
                    }
                    if (r.decision_note.isNotBlank()) {
                        SectionTitle("Decision")
                        Markdown(r.decision_note)
                        Text(listOfNotNull(r.decided_by_name, formatDate(r.decided_at)).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (r.description.isNotBlank()) {
                        SectionTitle("Details")
                        Markdown(r.description)
                    }
                    SectionTitle(if (detail.extras.comments.isEmpty()) "Comments" else "Comments (${detail.extras.comments.size})")
                    detail.extras.comments.forEach { c ->
                        CommentItem(c.author_name, c.created_at, c.body)
                        HorizontalDivider()
                    }
                    if (canCreate) {
                        Spacer(Modifier.height(8.dp))
                        Composer("Add a comment") { text, done -> act { api.commentOnRequest(r.key, text); done(); loader.reload() } }
                    }
                    if (detail.extras.history.isNotEmpty()) {
                        SectionTitle("History")
                        detail.extras.history.take(10).forEach { h ->
                            Column(Modifier.padding(vertical = 4.dp)) {
                                Text(h.summary.ifBlank { h.action }, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    listOf(h.actor_name, viaText(h.via), relativeTime(h.at)).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(48.dp))
                }
            }
        }
    }
}
