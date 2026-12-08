package com.encondata.harbormaster.ui.wiki

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.encondata.harbormaster.AppViewModel
import com.encondata.harbormaster.Screen
import com.encondata.harbormaster.data.WikiPageRef
import com.encondata.harbormaster.ui.EmptyState
import com.encondata.harbormaster.ui.LocalApi
import com.encondata.harbormaster.ui.Loaded
import com.encondata.harbormaster.ui.Markdown
import com.encondata.harbormaster.ui.Pill
import com.encondata.harbormaster.ui.SectionTitle
import com.encondata.harbormaster.ui.relativeTime
import com.encondata.harbormaster.ui.rememberLoader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WikiFolderScreen(vm: AppViewModel, id: String?, name: String) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        WikiFolderBody(
            folderId = id,
            modifier = Modifier.padding(padding).fillMaxSize(),
            openFolder = { fid, fname -> vm.open(Screen.WikiFolder(fid, fname)) },
            openPage = { vm.open(Screen.WikiPage(it)) },
        )
    }
}

/**
 * The folders and pages directly inside one wiki folder (null: the top), with a search across
 * every page the person can see. Read-only: editing stays on the web.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WikiFolderBody(folderId: String?, modifier: Modifier, openFolder: (String, String) -> Unit, openPage: (String) -> Unit) {
    val api = LocalApi.current
    val tree = rememberLoader(folderId) { api.wikiTree() }
    var query by rememberSaveable(folderId) { mutableStateOf("") }
    val search = rememberLoader(query) { if (query.isBlank()) emptyList() else api.wikiSearch(query) }

    Column(modifier) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("Search the wiki") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        )
        PullToRefreshBox(isRefreshing = tree.loading && tree.data != null, onRefresh = { tree.reload() }, modifier = Modifier.fillMaxSize()) {
            if (query.isNotBlank()) {
                Loaded(search) { results ->
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
                        if (results.isEmpty() && !search.loading) item { EmptyState("No pages match.") }
                        items(results, key = { it.id }) { PageRow(it) { openPage(it.id) } }
                    }
                }
            } else {
                Loaded(tree) { t ->
                    val folders = t.folders.filter { it.parent_id == folderId }
                    val pages = t.pages.filter { it.folder_id == folderId }
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
                        if (folders.isEmpty() && pages.isEmpty()) item { EmptyState("This folder is empty.") }
                        items(folders, key = { "f" + it.id }) { f ->
                            val inside = t.pages.count { it.folder_id == f.id } + t.folders.count { it.parent_id == f.id }
                            ListItem(
                                headlineContent = { Text(f.name, fontWeight = FontWeight.Medium) },
                                supportingContent = { Text(if (inside == 1) "1 item" else "$inside items") },
                                leadingContent = { Icon(Icons.Filled.Menu, null, tint = MaterialTheme.colorScheme.primary) },
                                modifier = Modifier.clickable { openFolder(f.id, f.name) },
                            )
                            HorizontalDivider()
                        }
                        items(pages, key = { "p" + it.id }) { PageRow(it) { openPage(it.id) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageRow(p: WikiPageRef, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(p.title) },
        supportingContent = {
            Text(
                p.snippet?.replace(Regex("<[^>]+>"), "")?.takeIf { it.isNotBlank() } ?: "Updated ${relativeTime(p.updated_at)}",
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = { Icon(Icons.AutoMirrored.Filled.List, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        modifier = Modifier.clickable(onClick = onClick),
    )
    HorizontalDivider()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WikiPageScreen(vm: AppViewModel, id: String) {
    val api = LocalApi.current
    val loader = rememberLoader(id) { api.wikiPage(id) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(loader.data?.title ?: "Wiki", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.padding(padding).fillMaxSize()) {
            Loaded(loader) { page ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    if (page.path.isNotEmpty()) {
                        Text(page.path.joinToString(" / "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(page.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 6.dp))
                    Text(
                        listOfNotNull("Version ${page.version}", page.updated_by_name, relativeTime(page.updated_at)).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (page.tags.isNotEmpty()) {
                        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { page.tags.forEach { Pill("#$it") } }
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))
                    if (page.content.isBlank()) EmptyState("This page is empty.") else Markdown(page.content)
                    if (page.comments > 0) {
                        SectionTitle("Comments")
                        Text("${page.comments} comment(s) on this page. Open it on the web to read and reply.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(48.dp))
                }
            }
        }
    }
}
