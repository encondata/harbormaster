package com.encondata.harbormaster.ui.board

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.encondata.harbormaster.AppViewModel
import com.encondata.harbormaster.Screen
import com.encondata.harbormaster.data.Card
import com.encondata.harbormaster.data.Column
import com.encondata.harbormaster.data.Perm
import com.encondata.harbormaster.data.Project
import com.encondata.harbormaster.ui.Dot
import com.encondata.harbormaster.ui.EmptyState
import com.encondata.harbormaster.ui.KeyText
import com.encondata.harbormaster.ui.LocalApi
import com.encondata.harbormaster.ui.LocalNotify
import com.encondata.harbormaster.ui.Loaded
import com.encondata.harbormaster.ui.Pill
import com.encondata.harbormaster.ui.columnColor
import com.encondata.harbormaster.ui.formatDate
import com.encondata.harbormaster.ui.priorityColor
import com.encondata.harbormaster.ui.rememberAction
import com.encondata.harbormaster.ui.rememberLoader
import kotlinx.coroutines.launch

/**
 * A board on a phone: one column per page (swipe or tap a tab), cards top to bottom. Tap a card to
 * open it; long-press to move it to another column. Search narrows every column at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardTab(vm: AppViewModel, project: Project, tick: Int, modifier: Modifier) {
    val api = LocalApi.current
    val boards = project.activeBoards
    if (boards.isEmpty()) return EmptyState("This project has no boards yet.", modifier)
    var boardKey by rememberSaveable(project.key) { mutableStateOf(boards.first().key) }
    val board = boards.firstOrNull { it.key == boardKey } ?: boards.first()
    var query by rememberSaveable(project.key) { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    val loader = rememberLoader(project.key, board.key, query) { api.cards(project.key, board.key, query.ifBlank { null }) }
    LaunchedEffect(tick) { if (tick > 0) loader.reload() }

    val columns = board.columns
    val pager = rememberPagerState(pageCount = { columns.size })
    val scope = rememberCoroutineScope()
    var moving by remember { mutableStateOf<Card?>(null) }
    var adding by remember { mutableStateOf(false) }
    val act = rememberAction()
    val notify = LocalNotify.current
    val dark = vm.darkTheme

    Box(modifier) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                BoardPicker(boards.map { it.key to it.name }, board.name) { boardKey = it }
                Spacer(Modifier.weight(1f))
                if (!searching) {
                    TextButton(onClick = { searching = true }) {
                        Icon(Icons.Filled.Search, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Search")
                    }
                }
            }
            if (searching) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search cards") },
                    singleLine = true,
                    trailingIcon = { TextButton(onClick = { query = ""; searching = false }) { Text("Clear") } },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                )
            }
            if (columns.isEmpty()) return@Column EmptyState("This board has no columns.")
            val cards = loader.data.orEmpty()
            PrimaryScrollableTabRow(selectedTabIndex = pager.currentPage.coerceAtMost(columns.lastIndex), edgePadding = 12.dp) {
                columns.forEachIndexed { i, col ->
                    val n = cards.count { it.column_id == col.id }
                    Tab(
                        selected = pager.currentPage == i,
                        onClick = { scope.launch { pager.animateScrollToPage(i) } },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Dot(columnColor(col.color, dark), 8)
                                Spacer(Modifier.width(6.dp))
                                Text(col.name, maxLines = 1)
                                Spacer(Modifier.width(6.dp))
                                Text("$n" + (col.wip_limit?.let { "/$it" } ?: ""), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                    )
                }
            }
            PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.fillMaxSize()) {
                Loaded(loader) { all ->
                    HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                        val col = columns[page]
                        val inCol = all.filter { it.column_id == col.id }
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (inCol.isEmpty()) item { EmptyState(if (query.isBlank()) "No cards in ${col.name}." else "No matching cards in ${col.name}.") }
                            items(inCol, key = { it.id }) { card ->
                                CardTile(
                                    card,
                                    onClick = { vm.open(Screen.Card(card.key)) },
                                    onLongClick = if (project.can(Perm.CARD_MOVE)) ({ moving = card }) else null,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (project.can(Perm.CARD_CREATE)) {
            FloatingActionButton(onClick = { adding = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "Add card")
            }
        }
    }

    moving?.let { card ->
        MoveSheet(card, columns, dark, onDismiss = { moving = null }) { col ->
            moving = null
            act {
                api.moveCard(card.key, col.id)
                notify("Moved ${card.key} to ${col.name}")
                loader.reload()
            }
        }
    }

    if (adding) {
        val startColumn = columns.getOrNull(pager.currentPage)
        AddCardDialog(columns, startColumn, onDismiss = { adding = false }) { title, col ->
            adding = false
            act {
                val c = api.createCard(project.key, board.key, title, col?.id)
                notify("Added ${c.key}")
                loader.reload()
            }
        }
    }
}

@Composable
private fun BoardPicker(boards: List<Pair<String, String>>, current: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, enabled = boards.size > 1) {
            Text(current, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            if (boards.size > 1) Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose board")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for ((key, name) in boards) DropdownMenuItem(text = { Text(name) }, onClick = { open = false; onPick(key) })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun CardTile(card: Card, onClick: () -> Unit, onLongClick: (() -> Unit)?) {
    Card(
        Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KeyText(card.key)
                Spacer(Modifier.weight(1f))
                card.priority?.let {
                    Dot(priorityColor(it), 8)
                    Spacer(Modifier.width(4.dp))
                    Text(it.replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(card.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 4.dp))
            val meta = listOfNotNull(
                card.area_name,
                card.assignee_name,
                card.due_date?.let { "Due ${formatDate(it)}" },
                card.comment_count.takeIf { it > 0 }?.let { if (it == 1) "1 comment" else "$it comments" },
            )
            if (meta.isNotEmpty()) Text(meta.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (card.tags.isNotEmpty()) {
                FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    card.tags.forEach { Pill(it) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveSheet(card: Card, columns: List<Column>, dark: Boolean, onDismiss: () -> Unit, onPick: (Column) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text("Move ${card.key} to…", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            items(columns, key = { it.id }) { col ->
                val here = col.id == card.column_id
                ListItem(
                    headlineContent = { Text(col.name, fontWeight = if (here) FontWeight.SemiBold else FontWeight.Normal) },
                    supportingContent = if (here) ({ Text("Current column") }) else null,
                    leadingContent = { Dot(columnColor(col.color, dark)) },
                    modifier = Modifier.combinedClickableIf(!here) { onPick(col) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableIf(enabled: Boolean, onClick: () -> Unit) =
    if (enabled) this.combinedClickable(onClick = onClick) else this

@Composable
private fun AddCardDialog(columns: List<Column>, start: Column?, onDismiss: () -> Unit, onAdd: (String, Column?) -> Unit) {
    var title by remember { mutableStateOf("") }
    var column by remember { mutableStateOf(start) }
    var open by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New card") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                Box {
                    TextButton(onClick = { open = true }) {
                        Text("Column: ${column?.name ?: "first column"}")
                        Icon(Icons.Filled.ArrowDropDown, null)
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        columns.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { column = c; open = false }) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(title.trim(), column) }, enabled = title.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
