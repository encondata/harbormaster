package com.encondata.harbormaster.ui.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.encondata.harbormaster.data.Card
import com.encondata.harbormaster.data.PRIORITIES
import com.encondata.harbormaster.data.Project
import com.encondata.harbormaster.ui.LocalApi
import com.encondata.harbormaster.ui.LocalNotify
import com.encondata.harbormaster.ui.rememberAction
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

private val DATE = Regex("""^\d{4}-\d{2}-\d{2}$""")

/** Edits a card's main fields. Only what changed is sent, so it can't overwrite someone else's edit to another field. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditCardSheet(project: Project, card: Card, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val api = LocalApi.current
    val notify = LocalNotify.current
    val act = rememberAction()
    var title by remember { mutableStateOf(card.title) }
    var description by remember { mutableStateOf(card.description) }
    var priority by remember { mutableStateOf(card.priority) }
    var areaId by remember { mutableStateOf(card.area_id) }
    var due by remember { mutableStateOf(card.due_date.orEmpty()) }
    var estimate by remember { mutableStateOf(card.estimate) }
    var tags by remember { mutableStateOf(card.tags.joinToString(", ")) }
    var saving by remember { mutableStateOf(false) }
    val dueOk = due.isBlank() || DATE.matches(due.trim())

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Edit ${card.key}", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(title, { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Picker("Priority", priority?.replaceFirstChar(Char::uppercase) ?: "None", listOf<Pair<String?, String>>(null to "None") + PRIORITIES.map { it to it.replaceFirstChar(Char::uppercase) }) { priority = it }
                Picker("Area", project.areas.firstOrNull { it.id == areaId }?.name ?: "None", listOf<Pair<String?, String>>(null to "None") + project.areas.map { it.id to it.name }) { areaId = it }
            }
            OutlinedTextField(
                due, { due = it },
                label = { Text("Due date (YYYY-MM-DD)") },
                isError = !dueOk,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(estimate, { estimate = it }, label = { Text("Estimate") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(tags, { tags = it }, label = { Text("Tags (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(description, { description = it }, label = { Text("Description (markdown)") }, minLines = 5, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.padding(4.dp))
                Button(
                    enabled = title.isNotBlank() && dueOk && !saving,
                    onClick = {
                        val newTags = tags.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
                        val changes = buildJsonObject {
                            if (title.trim() != card.title) put("title", JsonPrimitive(title.trim()))
                            if (description != card.description) put("description", JsonPrimitive(description))
                            if (priority != card.priority) put("priority", priority?.let(::JsonPrimitive) ?: JsonNull)
                            if (areaId != card.area_id) put("area", areaId?.let(::JsonPrimitive) ?: JsonNull)
                            val d = due.trim().ifBlank { null }
                            if (d != card.due_date) put("due_date", d?.let(::JsonPrimitive) ?: JsonNull)
                            if (estimate.trim() != card.estimate) put("estimate", JsonPrimitive(estimate.trim()))
                            if (newTags != card.tags) put("tags", JsonArray(newTags.map(::JsonPrimitive)))
                        }
                        if (changes.isEmpty()) return@Button onDismiss()
                        saving = true
                        act {
                            try {
                                api.updateCard(card.key, changes)
                                notify("Saved ${card.key}")
                                onSaved()
                            } finally {
                                saving = false
                            }
                        }
                    },
                ) { Text(if (saving) "Saving…" else "Save") }
            }
        }
    }
}

@Composable
private fun <T> Picker(label: String, current: String, options: List<Pair<T, String>>, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Text("$label: $current")
            Icon(Icons.Filled.ArrowDropDown, null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (v, name) -> DropdownMenuItem(text = { Text(name) }, onClick = { open = false; onPick(v) }) }
        }
    }
}
