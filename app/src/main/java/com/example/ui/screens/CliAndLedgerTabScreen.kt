package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CliLine
import com.example.model.EvidenceEntry
import com.example.model.EvidenceSeverity
import com.example.ui.UiState
import com.example.ui.theme.AmberEngineZone
import com.example.ui.theme.CyanUiZone
import com.example.ui.theme.EmeraldEvidenceZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CliAndLedgerTabScreen(
    cliHistory: List<CliLine>,
    evidenceState: UiState<List<EvidenceEntry>>,
    onExecuteCli: (String) -> Unit,
    onDeleteEvidence: (String) -> Unit
) {
    var selectedMode by rememberSaveable { mutableIntStateOf(0) } // 0 = CLI, 1 = Evidence Ledger
    var cliInput by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedMode == 0,
                onClick = { selectedMode = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                icon = { Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tab_cli_mode")
            ) {
                Text("CLI (main.rs)")
            }
            SegmentedButton(
                selected = selectedMode == 1,
                onClick = { selectedMode = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = { Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tab_ledger_mode")
            ) {
                Text("Evidence Ledger")
            }
        }

        if (selectedMode == 0) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("status", "tools", "inspect", "parse", "disasm", "check", "ledger", "render-ping").forEach { cmd ->
                    AssistChip(
                        onClick = { onExecuteCli(cmd) },
                        label = { Text(cmd, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(cliHistory, key = { it.id }) { line ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "forge> ${line.prompt}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberEngineZone
                            )
                            Text(
                                text = line.output,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (line.isError) MaterialTheme.colorScheme.error else CyanUiZone
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = cliInput,
                    onValueChange = { cliInput = it },
                    placeholder = { Text("Enter CLI command (e.g. rebuild add logging)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("cli_command_input")
                )
                IconButton(
                    onClick = {
                        if (cliInput.isNotBlank()) {
                            onExecuteCli(cliInput)
                            cliInput = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("cli_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Run CLI command", tint = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            when (evidenceState) {
                UiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Text(
                        text = evidenceState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                is UiState.Success -> {
                    val entries = evidenceState.data
                    if (entries.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No evidence entries recorded yet. Inspect a file or run AI Rebuild to append tamper-evident records to the ledger.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(entries, key = { it.id }) { entry ->
                                val sevColor = when (entry.parsedSeverity) {
                                    EvidenceSeverity.PASS -> EmeraldEvidenceZone
                                    EvidenceSeverity.WARN -> AmberEngineZone
                                    EvidenceSeverity.FAIL -> MaterialTheme.colorScheme.error
                                    EvidenceSeverity.INFO -> CyanUiZone
                                }
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, sevColor.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = sevColor.copy(alpha = 0.16f)
                                                ) {
                                                    Text(
                                                        text = entry.toolModule,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = sevColor,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                                Text(
                                                    text = entry.parsedCategory.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(onClick = { onDeleteEvidence(entry.id) }) {
                                                Icon(
                                                    Icons.Filled.DeleteOutline,
                                                    contentDescription = "Delete evidence entry",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (entry.detail.isNotBlank()) {
                                            Text(
                                                text = entry.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (entry.digest.isNotBlank()) {
                                            Text(
                                                text = "digest: ${entry.digest.take(36)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyanUiZone
                                            )
                                        }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(16.dp)) }
                        }
                    }
                }
            }
        }
    }
}
