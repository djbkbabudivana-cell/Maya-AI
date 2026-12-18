package com.babudivana.maya.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.database.TaskRecordEntity
import com.babudivana.maya.ui.components.EmptyStateView
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.theme.LocalMayaColors
import com.babudivana.maya.utils.Formatters
import org.json.JSONArray

private val TASK_FILTERS = listOf("ALL", "COMPLETED", "PARTIAL", "FAILED", "WAITING_PERMISSION", "WAITING_CONFIRMATION")

@Composable
fun TasksScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    val ext = LocalMayaColors.current
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf("ALL") }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(tasks, filter) {
        if (filter == "ALL") tasks else tasks.filter { it.status == filter }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "Task Verification Log",
            subtitle = "${tasks.size} recorded tasks • Honest outcome tracking",
            onBack = onBack,
            trailing = {
                if (tasks.isNotEmpty()) {
                    IconButton(onClick = { viewModel.clearAllTasks() }) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear all tasks", tint = ext.errorSoft)
                    }
                }
            }
        )

        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TASK_FILTERS.forEach { status ->
                FilterChip(
                    selected = filter == status,
                    onClick = { filter = status },
                    label = { Text(status.replace("_", " ")) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.TaskAlt,
                title = "No Tasks Logged",
                subtitle = "Give Maya a command like 'Open YouTube and scroll down' to see verified execution reports here."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { task ->
                    TaskReportCard(
                        task = task,
                        expanded = expandedId == task.id,
                        onToggle = { expandedId = if (expandedId == task.id) null else task.id },
                        onDelete = { viewModel.deleteTask(task.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskReportCard(
    task: TaskRecordEntity,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalMayaColors.current
    val dotColor = when (task.status) {
        "COMPLETED" -> ext.success
        "PARTIAL", "WAITING_PERMISSION", "WAITING_CONFIRMATION" -> ext.warning
        else -> ext.errorSoft
    }

    MayaGlassCard(onClick = onToggle, borderColor = dotColor.copy(alpha = 0.42f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatusPill(label = task.status.replace("_", " "), dotColor = dotColor)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${task.executionTimeMs} ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete task", tint = ext.errorSoft)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(task.command, style = MaterialTheme.typography.titleSmall)
        Text(task.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "${task.id} • ${task.brainSource} • ${Formatters.formatDateTime(task.timestamp)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val results = remember(task.actionResultsJson) {
                    runCatching { JSONArray(task.actionResultsJson) }.getOrNull()
                }
                if (results != null && results.length() > 0) {
                    Text("Action Verification Details:", style = MaterialTheme.typography.labelLarge, color = ext.glowSecondary)
                    for (i in 0 until results.length()) {
                        val obj = results.getJSONObject(i)
                        val flag = if (obj.optBoolean("verified")) "✓" else "✗"
                        Text(
                            "$flag ${obj.optString("description")}: ${obj.optString("detail")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (task.errors.isNotBlank()) {
                    Text("Errors: ${task.errors}", style = MaterialTheme.typography.bodySmall, color = ext.errorSoft)
                }
            }
        }
    }
}
