package com.encondata.harbormaster.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.encondata.harbormaster.data.BoardSummary
import com.encondata.harbormaster.data.Perm
import com.encondata.harbormaster.data.Project
import com.encondata.harbormaster.ui.Dot
import com.encondata.harbormaster.ui.EmptyState
import com.encondata.harbormaster.ui.LocalApi
import com.encondata.harbormaster.ui.LocalNotify
import com.encondata.harbormaster.ui.Loaded
import com.encondata.harbormaster.ui.Markdown
import com.encondata.harbormaster.ui.SectionTitle
import com.encondata.harbormaster.ui.board.viaText
import com.encondata.harbormaster.ui.columnColor
import com.encondata.harbormaster.ui.formatDate
import com.encondata.harbormaster.ui.relativeTime
import com.encondata.harbormaster.ui.rememberAction
import com.encondata.harbormaster.ui.rememberLoader
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** The web Summary page: each board's parity score, cards per column and per area, then recent activity. */
@Composable
fun SummaryTab(project: Project, tick: Int, modifier: Modifier) {
    val api = LocalApi.current
    val loader = rememberLoader(project.key) { api.summary(project.key) }
    LaunchedEffect(tick) { if (tick > 0) loader.reload() }
    val dark = MaterialTheme.colorScheme.background.luminanceIsDark()

    PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = modifier) {
        Loaded(loader) { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                s.latest_update?.let { u ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Latest update", style = MaterialTheme.typography.labelMedium)
                            Text(u.title, fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(period(u.period_start, u.period_end).ifBlank { null }, u.hours?.let { "${fmtHours(it)} h" }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                s.boards.forEach { b -> BoardSummaryCard(project, b, dark) }
                if (s.recent.isNotEmpty()) {
                    SectionTitle("Recent activity")
                    s.recent.forEach { a ->
                        Column(Modifier.padding(vertical = 5.dp)) {
                            Text(a.summary.ifBlank { a.action }, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                listOf(a.actor_name, viaText(a.via), relativeTime(a.at)).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

private fun androidx.compose.ui.graphics.Color.luminanceIsDark() = (0.299 * red + 0.587 * green + 0.114 * blue) < 0.5

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoardSummaryCard(project: Project, b: BoardSummary, dark: Boolean) {
    SectionTitle(b.board.name)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                if (b.board.parity_enabled && b.totals.parity != null) {
                    Text(pct(b.totals.parity), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    Text("parity", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                    Spacer(Modifier.weight(1f))
                }
                Text("${b.totals.total} cards", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
            }
            StackBar(b, b.totals.counts, b.totals.total, dark, Modifier.padding(vertical = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                b.columns.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(columnColor(c.color, dark), 8)
                        Spacer(Modifier.width(4.dp))
                        Text("${c.name} ", style = MaterialTheme.typography.bodySmall)
                        Text("${b.totals.counts[c.id] ?: 0}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            val areas = b.areas.sortedByDescending { it.total }
            if (areas.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                areas.forEach { a ->
                    val name = project.areas.firstOrNull { it.id == a.area_id }?.name ?: "No area"
                    Column(Modifier.padding(top = 10.dp)) {
                        Row {
                            Text(name, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Text(
                                listOfNotNull(a.parity?.takeIf { b.board.parity_enabled }?.let(::pct), "${a.total}").joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StackBar(b, a.counts, a.total, dark, Modifier.padding(top = 4.dp), height = 6)
                    }
                }
            }
        }
    }
}

/** One bar split by column, each part in its column's colour and as wide as its share of cards. */
@Composable
private fun StackBar(b: BoardSummary, counts: Map<String, Int>, total: Int, dark: Boolean, modifier: Modifier, height: Int = 10) {
    Row(modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        if (total > 0) b.columns.forEach { c ->
            val n = counts[c.id] ?: 0
            if (n > 0) Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(columnColor(c.color, dark)))
        }
    }
}

private fun pct(v: Double) = "${Math.round(v * 100)}%"
private fun fmtHours(h: Double) = if (h % 1.0 == 0.0) h.toLong().toString() else "%.1f".format(h)
private fun period(a: String?, b: String?) = listOfNotNull(a, b).joinToString(" – ") { formatDate(it) }

/** The weekly progress updates (the sheet's Weekly Summary tab), newest first. */
@Composable
fun UpdatesTab(project: Project, tick: Int, modifier: Modifier) {
    val api = LocalApi.current
    val act = rememberAction()
    val notify = LocalNotify.current
    val loader = rememberLoader(project.key) { api.updates(project.key) }
    LaunchedEffect(tick) { if (tick > 0) loader.reload() }
    var expanded by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }

    Box(modifier) {
        PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.fillMaxSize()) {
            Loaded(loader) { list ->
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (list.isEmpty()) item { EmptyState("No progress updates yet.") }
                    items(list, key = { it.id }) { u ->
                        val open = expanded == u.id || list.first().id == u.id && expanded == null
                        Card(
                            Modifier.fillMaxWidth().clickable { expanded = if (open) "" else u.id },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text(u.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    listOfNotNull(
                                        period(u.period_start, u.period_end).ifBlank { null },
                                        u.hours?.let { "${fmtHours(it)} h" + (u.hours_note.takeIf(String::isNotBlank)?.let { n -> " ($n)" } ?: "") },
                                        u.updated_by_name ?: u.created_by_name,
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (open && u.body.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Markdown(u.body)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (project.can(Perm.UPDATE_WRITE)) {
            FloatingActionButton(onClick = { adding = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "New update")
            }
        }
    }

    if (adding) {
        NewUpdateDialog(onDismiss = { adding = false }) { title, start, end, body, hours ->
            adding = false
            act {
                api.addUpdate(project.key, title, start, end, body, hours)
                notify("Update saved")
                loader.reload()
            }
        }
    }
}

private val DATE = Regex("""^\d{4}-\d{2}-\d{2}$""")

@Composable
private fun NewUpdateDialog(onDismiss: () -> Unit, onSave: (String, String?, String?, String, Double?) -> Unit) {
    // Defaults to this week, Monday to Friday, like a weekly summary.
    val monday = remember { LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    var title by remember { mutableStateOf("Week of ${formatDate(monday.toString())}") }
    var start by remember { mutableStateOf(monday.toString()) }
    var end by remember { mutableStateOf(monday.plusDays(4).toString()) }
    var body by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("") }
    val datesOk = (start.isBlank() || DATE.matches(start)) && (end.isBlank() || DATE.matches(end))
    val hoursOk = hours.isBlank() || hours.toDoubleOrNull()?.let { it >= 0 } == true
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New progress update") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(start, { start = it }, label = { Text("From") }, singleLine = true, isError = start.isNotBlank() && !DATE.matches(start), modifier = Modifier.weight(1f))
                    OutlinedTextField(end, { end = it }, label = { Text("To") }, singleLine = true, isError = end.isNotBlank() && !DATE.matches(end), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(hours, { hours = it }, label = { Text("Hours (optional)") }, singleLine = true, isError = !hoursOk, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(body, { body = it }, label = { Text("What happened (markdown)") }, minLines = 5, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && datesOk && hoursOk, onClick = {
                onSave(title.trim(), start.ifBlank { null }, end.ifBlank { null }, body, hours.toDoubleOrNull())
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
