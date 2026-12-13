package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.InspectionEngine
import com.example.model.DiagramNodeId
import com.example.model.ProjectPhase
import com.example.model.WorkbenchDestination
import com.example.model.WorkflowSession
import com.example.ui.UiState
import com.example.ui.components.DiagramGraphView
import com.example.ui.theme.AmberEngineZone
import com.example.ui.theme.CyanUiZone
import com.example.ui.theme.EmeraldEvidenceZone
import com.example.ui.theme.RoseAiZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkbenchTabScreen(
    sessionsState: UiState<List<WorkflowSession>>,
    activeSession: WorkflowSession?,
    selectedNode: DiagramNodeId,
    onSelectNode: (DiagramNodeId) -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onImportFile: (Uri) -> Unit,
    onCreatePresetSession: (name: String, fileName: String, content: String) -> Unit,
    onNavigate: (WorkbenchDestination) -> Unit
) {
    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportFile(uri)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Target Management (target.rs)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Import any local binary/source file or load a Rust/JSON target into Session.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { filePicker.launch(arrayOf("*/*")) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_target_button")
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open File")
                        }

                        FilledTonalButton(
                            onClick = {
                                onCreatePresetSession(
                                    "Workflow Session Core",
                                    "session.rs",
                                    RUST_SESSION_SAMPLE
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("load_rust_preset_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("New Rust Target")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                onCreatePresetSession(
                                    "Deep Inspect Module",
                                    "deep.rs",
                                    RUST_INSPECT_SAMPLE
                                )
                            },
                            label = { Text("Sample: deep.rs") },
                            leadingIcon = { Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        AssistChip(
                            onClick = {
                                onCreatePresetSession(
                                    "Build Config Manifest",
                                    "manifest.json",
                                    JSON_MANIFEST_SAMPLE
                                )
                            },
                            label = { Text("Sample: manifest.json") },
                            leadingIcon = { Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Architecture Diagram (Tap any node)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = AmberEngineZone.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = selectedNode.moduleFile,
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberEngineZone,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    DiagramGraphView(
                        selectedNode = selectedNode,
                        onSelectNode = { node ->
                            onSelectNode(node)
                            when (node) {
                                DiagramNodeId.CLI -> onNavigate(WorkbenchDestination.CLI_LEDGER)
                                DiagramNodeId.EVIDENCE_LEDGER -> onNavigate(WorkbenchDestination.CLI_LEDGER)
                                DiagramNodeId.INSPECTION_TOOLS,
                                DiagramNodeId.FILE_ANALYSIS,
                                DiagramNodeId.DISASSEMBLY,
                                DiagramNodeId.FORMAT_PARSING,
                                DiagramNodeId.BROWSER_VIEWER,
                                DiagramNodeId.ORIGINAL_TARGET -> onNavigate(WorkbenchDestination.INSPECT)
                                DiagramNodeId.AI_PROVIDERS,
                                DiagramNodeId.REBUILD_WORKFLOW,
                                DiagramNodeId.BUILD_CHECKS,
                                DiagramNodeId.CODING_AGENT,
                                DiagramNodeId.WORKSPACE -> onNavigate(WorkbenchDestination.REBUILD)
                                DiagramNodeId.SETTINGS -> onNavigate(WorkbenchDestination.SETTINGS)
                                else -> Unit
                            }
                        }
                    )
                }
            }
        }

        item {
            Text(
                text = "Active Sessions (session.rs)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        when (sessionsState) {
            UiState.Loading -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = sessionsState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                val list = sessionsState.data
                if (list.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No sessions yet. Open a local file or tap 'New Rust Target' above to start inspecting and rebuilding.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(list, key = { it.id }) { session ->
                        val isSelected = activeSession?.id == session.id
                        val phaseColor = when (session.parsedPhase) {
                            ProjectPhase.VERIFIED -> EmeraldEvidenceZone
                            ProjectPhase.RECONSTRUCTING -> RoseAiZone
                            ProjectPhase.INSPECTING -> CyanUiZone
                            ProjectPhase.FAILED -> MaterialTheme.colorScheme.error
                            else -> AmberEngineZone
                        }
                        Card(
                            onClick = { onSelectSession(session.id) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                } else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("session_card_${session.id}")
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${session.targetName} · ${session.targetFormat} · ${session.targetSizeBytes} B",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = phaseColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = session.parsedPhase.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = phaseColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    IconButton(onClick = { onDeleteSession(session.id) }) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Delete session",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (session.summary.isNotBlank()) {
                                    Text(
                                        text = session.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onNavigate(WorkbenchDestination.INSPECT) },
                                            modifier = Modifier.height(40.dp)
                                        ) {
                                            Text("Inspect")
                                        }
                                        Button(
                                            onClick = { onNavigate(WorkbenchDestination.REBUILD) },
                                            modifier = Modifier.height(40.dp)
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("AI Rebuild")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Tool Registry (tool.rs)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(InspectionEngine.toolRegistry) { tool ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tool.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = tool.moduleName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

private val RUST_SESSION_SAMPLE = """
pub struct Session {
    pub target_id: String,
    pub workspace: String,
    pub phase: ProjectPhase,
}

impl Session {
    pub fn dispatch(&mut self, tool: &str) -> Result<EvidenceRecord, EngineError> {
        let report = verify::parse_headers(&self.target_id)?;
        deep::analyze_entropy(&report)
    }
}
""".trimIndent()

private val RUST_INSPECT_SAMPLE = """
pub fn inspect_target(bytes: &[u8]) -> InspectionReport {
    let magic = &bytes[..4.min(bytes.len())];
    let entropy = native::shannon_entropy(bytes);
    let disasm = program::decode_instructions(bytes);
    InspectionReport { magic: magic.to_vec(), entropy, disasm }
}
""".trimIndent()

private val JSON_MANIFEST_SAMPLE = """
{
  "workbench": "ForgeBench",
  "engine": "session.rs",
  "modules": ["target.rs", "project.rs", "workspace.rs", "settings.rs", "tool.rs"],
  "providers": ["firebase_ai_logic", "render_worker"]
}
""".trimIndent()
