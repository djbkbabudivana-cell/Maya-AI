package com.babudivana.maya.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.database.MemoryEntity
import com.babudivana.maya.ui.components.EmptyStateView
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.theme.LocalMayaColors
import com.babudivana.maya.utils.Formatters

private val MEMORY_CATEGORIES = listOf("All", "Personal", "Preference", "Instruction", "Work", "Routine", "Contact")

@Composable
fun MemoryScreen(
    viewModel: MayaViewModel,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onOpenBackup: () -> Unit = {}
) {
    val ext = LocalMayaColors.current
    val memories by viewModel.memories.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filtered = remember(memories, searchQuery, selectedCategory) {
        memories.filter { mem ->
            val catMatch = selectedCategory == "All" || mem.category.equals(selectedCategory, ignoreCase = true)
            val qMatch = searchQuery.isBlank() ||
                mem.title.contains(searchQuery, true) ||
                mem.content.contains(searchQuery, true) ||
                mem.category.contains(searchQuery, true)
            catMatch && qMatch
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = ext.glowPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("memory_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add memory")
            }
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
            MayaTopBar(
                title = "Personal Memory",
                subtitle = "${memories.size} saved items • Local Room Vault",
                onBack = if (showBackButton) onBack else null,
                trailing = {
                    IconButton(onClick = onOpenBackup, modifier = Modifier.testTag("memory_backup_button")) {
                        Icon(Icons.Default.CloudUpload, contentDescription = "Backup & Restore", tint = ext.glowSecondary)
                    }
                }
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search memories, preferences, instructions...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("memory_search_input")
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MEMORY_CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Psychology,
                    title = if (memories.isEmpty()) "No Memories Yet" else "No Matching Memories",
                    subtitle = "Tap + to save personal preferences, user instructions, or tell Maya 'yaad rakho ki...'."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { mem ->
                        MayaGlassCard(
                            borderColor = if (mem.isImportant) ext.glowSecondary.copy(alpha = 0.55f) else ext.cardBorderSubtle
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mem.category.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.glowPrimary
                                    )
                                    Text(
                                        text = mem.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.updateMemory(mem.copy(isImportant = !mem.isImportant)) }
                                ) {
                                    Icon(
                                        imageVector = if (mem.isImportant) Icons.Default.Star else Icons.Default.StarOutline,
                                        contentDescription = "Toggle important",
                                        tint = if (mem.isImportant) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = mem.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Updated ${Formatters.formatDateTime(mem.updatedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row {
                                    IconButton(onClick = { editingMemory = mem }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit memory", tint = ext.accentCyan, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { viewModel.deleteMemory(mem) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete memory", tint = ext.errorSoft, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingMemory != null) {
        MemoryEditorDialog(
            initial = editingMemory,
            onDismiss = {
                showCreateDialog = false
                editingMemory = null
            },
            onSave = { title, content, category, important ->
                val target = editingMemory
                if (target != null) {
                    viewModel.updateMemory(
                        target.copy(title = title, content = content, category = category, isImportant = important)
                    )
                } else {
                    viewModel.saveMemory(title, content, category, important)
                }
                showCreateDialog = false
                editingMemory = null
            }
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    initial: MemoryEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean) -> Unit
) {
    val ext = LocalMayaColors.current
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "Personal") }
    var important by remember { mutableStateOf(initial?.isImportant ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Save New Memory" else "Edit Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Memory Detail / Instruction") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MEMORY_CATEGORIES.filter { it != "All" }.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mark as Important")
                    Switch(checked = important, onCheckedChange = { important = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim(), content.trim(), category, important) },
                enabled = title.isNotBlank() && content.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
