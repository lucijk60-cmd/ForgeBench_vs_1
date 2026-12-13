package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DiagramNodeId
import com.example.ui.theme.AmberEngineZone
import com.example.ui.theme.CyanUiZone
import com.example.ui.theme.EmeraldEvidenceZone
import com.example.ui.theme.IndigoAgentAccent
import com.example.ui.theme.RoseAiZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagramGraphView(
    selectedNode: DiagramNodeId,
    onSelectNode: (DiagramNodeId) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. User Actor
        Surface(
            onClick = { onSelectNode(DiagramNodeId.USER) },
            shape = CircleShape,
            color = IndigoAgentAccent.copy(alpha = 0.2f),
            border = BorderStroke(
                width = if (selectedNode == DiagramNodeId.USER) 2.dp else 1.dp,
                color = IndigoAgentAccent
            ),
            modifier = Modifier
                .size(60.dp)
                .testTag("diagram_node_user")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Filled.Person, contentDescription = "User actor", tint = IndigoAgentAccent, modifier = Modifier.size(20.dp))
                Text("User", style = MaterialTheme.typography.labelSmall, color = IndigoAgentAccent)
            }
        }

        ConnectorBridge(label = "starts · runs · opens file", color = CyanUiZone)

        // 2. USER INTERFACES ZONE
        ZoneContainer(
            title = "USER INTERFACES",
            accent = CyanUiZone
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DiagramModuleChip(DiagramNodeId.DESKTOP_APP, selectedNode, CyanUiZone, onSelectNode)
                DiagramModuleChip(DiagramNodeId.WORKBENCH_UI, selectedNode, CyanUiZone, onSelectNode)
                DiagramModuleChip(DiagramNodeId.CLI, selectedNode, CyanUiZone, onSelectNode)
                DiagramModuleChip(DiagramNodeId.BROWSER_VIEWER, selectedNode, CyanUiZone, onSelectNode)
            }
        }

        ConnectorBridge(label = "drives", color = AmberEngineZone)

        // 3. WORKFLOW ENGINE ZONE
        ZoneContainer(
            title = "WORKFLOW ENGINE",
            accent = AmberEngineZone
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    DiagramModuleChip(DiagramNodeId.SESSION, selectedNode, AmberEngineZone, onSelectNode)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DiagramModuleChip(DiagramNodeId.TARGET_MGMT, selectedNode, AmberEngineZone, onSelectNode)
                    DiagramModuleChip(DiagramNodeId.PROJECT_STATE, selectedNode, AmberEngineZone, onSelectNode)
                    DiagramModuleChip(DiagramNodeId.WORKSPACE, selectedNode, AmberEngineZone, onSelectNode)
                    DiagramModuleChip(DiagramNodeId.SETTINGS, selectedNode, AmberEngineZone, onSelectNode)
                    DiagramModuleChip(DiagramNodeId.TOOL_REGISTRY, selectedNode, AmberEngineZone, onSelectNode)
                }
            }
        }

        ConnectorBridge(label = "coordinates & invokes & records", color = RoseAiZone)

        // 4. AI & RECONSTRUCTION + INSPECTION & EVIDENCE
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ZoneContainer(
                title = "AI & RECONSTRUCTION",
                accent = RoseAiZone,
                modifier = Modifier.weight(1f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiagramModuleChip(DiagramNodeId.AI_PROVIDERS, selectedNode, RoseAiZone, onSelectNode, fillWidth = true)
                    DiagramModuleChip(DiagramNodeId.REBUILD_WORKFLOW, selectedNode, RoseAiZone, onSelectNode, fillWidth = true)
                    DiagramModuleChip(DiagramNodeId.BUILD_CHECKS, selectedNode, RoseAiZone, onSelectNode, fillWidth = true)
                }
            }

            ZoneContainer(
                title = "INSPECTION & EVIDENCE",
                accent = EmeraldEvidenceZone,
                modifier = Modifier.weight(1f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiagramModuleChip(DiagramNodeId.INSPECTION_TOOLS, selectedNode, EmeraldEvidenceZone, onSelectNode, fillWidth = true)
                    DiagramModuleChip(DiagramNodeId.EVIDENCE_LEDGER, selectedNode, EmeraldEvidenceZone, onSelectNode, fillWidth = true)
                    DiagramModuleChip(DiagramNodeId.FILE_ANALYSIS, selectedNode, EmeraldEvidenceZone, onSelectNode, fillWidth = true)
                    DiagramModuleChip(DiagramNodeId.DISASSEMBLY, selectedNode, EmeraldEvidenceZone, onSelectNode, fillWidth = true)
                    DiagramModuleChip(DiagramNodeId.FORMAT_PARSING, selectedNode, EmeraldEvidenceZone, onSelectNode, fillWidth = true)
                }
            }
        }

        // 5. Bottom terminal actors: Coding agent & Original target
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DiagramModuleChip(
                node = DiagramNodeId.CODING_AGENT,
                selectedNode = selectedNode,
                accent = IndigoAgentAccent,
                onSelect = onSelectNode,
                fillWidth = true,
                modifier = Modifier.weight(1f)
            )
            DiagramModuleChip(
                node = DiagramNodeId.ORIGINAL_TARGET,
                selectedNode = selectedNode,
                accent = IndigoAgentAccent,
                onSelect = onSelectNode,
                fillWidth = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ZoneContainer(
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}

@Composable
private fun DiagramModuleChip(
    node: DiagramNodeId,
    selectedNode: DiagramNodeId,
    accent: Color,
    onSelect: (DiagramNodeId) -> Unit,
    fillWidth: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isSelected = selectedNode == node
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) accent.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .clickable { onSelect(node) }
            .testTag("diagram_node_${node.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = node.title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = node.moduleFile,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ConnectorBridge(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(18.dp)) {
                drawLine(
                    color = color,
                    start = Offset(size.width / 2, 0f),
                    end = Offset(size.width / 2, size.height),
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                )
            }
            Icon(
                imageVector = Icons.Filled.ArrowDownward,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
