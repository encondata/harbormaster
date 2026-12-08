package com.encondata.harbormaster.ui.project

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.encondata.harbormaster.AppViewModel
import com.encondata.harbormaster.Screen
import com.encondata.harbormaster.data.Project
import com.encondata.harbormaster.data.projectEvents
import com.encondata.harbormaster.ui.LocalApi
import com.encondata.harbormaster.ui.Loaded
import com.encondata.harbormaster.ui.board.BoardTab
import com.encondata.harbormaster.ui.rememberLoader
import com.encondata.harbormaster.ui.requests.RequestsTab
import com.encondata.harbormaster.ui.summary.SummaryTab
import com.encondata.harbormaster.ui.summary.UpdatesTab
import com.encondata.harbormaster.ui.wiki.WikiFolderBody

private enum class Tab(val label: String, val icon: ImageVector) {
    Board("Board", Icons.Filled.Home),
    Requests("Requests", Icons.Filled.Star),
    Wiki("Wiki", Icons.AutoMirrored.Filled.List),
    Summary("Summary", Icons.Filled.Info),
    Updates("Updates", Icons.Filled.DateRange),
}

/**
 * One project: its board, requests, wiki folder, summary and weekly updates. While it's open the
 * project's live change feed bumps [tick], and each tab reloads what it shows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectScreen(vm: AppViewModel, key: String) {
    val api = LocalApi.current
    var tick by rememberSaveable(key) { mutableIntStateOf(0) }
    var tab by rememberSaveable(key) { mutableIntStateOf(0) }
    val loader = rememberLoader(key) { api.project(key) }

    LaunchedEffect(key) {
        api.projectEvents(key).collect { e ->
            if (e.type.substringBefore('.') in setOf("project", "board", "column", "area", "request")) loader.reload()
            tick++
        }
    }

    val project = loader.data
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(project?.name ?: key, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Tab.entries[tab].label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = {
                            val open = project?.requests?.new ?: 0
                            if (t == Tab.Requests && open > 0) BadgedBox(badge = { Badge { Text("$open") } }) { Icon(t.icon, null) }
                            else Icon(t.icon, null)
                        },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Loaded(loader, Modifier.padding(padding)) { p ->
            val m = Modifier.padding(padding).fillMaxSize()
            when (Tab.entries[tab]) {
                Tab.Board -> BoardTab(vm, p, tick, m)
                Tab.Requests -> RequestsTab(vm, p, tick, m)
                Tab.Wiki -> ProjectWiki(vm, p, m)
                Tab.Summary -> SummaryTab(p, tick, m)
                Tab.Updates -> UpdatesTab(p, tick, m)
            }
        }
    }
}

@Composable
private fun ProjectWiki(vm: AppViewModel, p: Project, modifier: Modifier) {
    val folder = p.wiki_folder_id
    if (folder == null) {
        com.encondata.harbormaster.ui.EmptyState("This project has no wiki folder.", modifier)
    } else {
        WikiFolderBody(
            folderId = folder,
            modifier = modifier,
            openFolder = { id, name -> vm.open(Screen.WikiFolder(id, name)) },
            openPage = { vm.open(Screen.WikiPage(it)) },
        )
    }
}
