package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DiagramNodeId
import com.example.ui.theme.AmberEngineZone
import com.example.ui.theme.CyanUiZone
import com.example.ui.theme.EmeraldEvidenceZone
import com.example.ui.theme.IndigoAgentAccent
import com.example.ui.theme.RoseAiZone

/**
 * Interactive 1:1 architectural flowchart matching the user's uploaded system diagram:
 * User -> USER INTERFACES -> WORKFLOW ENGINE -> AI AND RECONSTRUCTION + INSPECTION AND EVIDENCE -> Coding agent / Original target.
 */
@Composable
fun DiagramGraphView(
    selectedNode: DiagramNodeId,
    onSelectNode: (DiagramNodeId) -> Unit,
    modifier: Modifier = Modifier
) {
    val hScroll = rememberScrollState()
    val canvasWidth = 680.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(hScroll),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.width(canvasWidth)) {
            // Background Connector Arrows Layer
            Canvas(
                modifier = Modifier
                    .width(canvasWidth)
                    .height(690.dp)
            ) {
                val w = size.width
                val cx = w * 0.50f
                val arrowColor = Color(0xFF94A3B8)
                val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))

                // User -> Desktop app ("starts"), CLI ("runs"), Browser viewer ("opens file")
                drawArrow(Offset(cx - 32f, 56f), Offset(w * 0.28f, 96f), arrowColor)
                drawArrow(Offset(cx, 56f), Offset(w * 0.50f, 96f), arrowColor)
                drawArrow(Offset(cx + 32f, 56f), Offset(w * 0.72f, 96f), arrowColor)

                // User -> Rebuild workflow on far left ("requests changes")
                drawElbowPath(
                    points = listOf(
                        Offset(cx - 42f, 34f),
                        Offset(w * 0.04f, 34f),
                        Offset(w * 0.04f, 465f),
                        Offset(w * 0.25f, 465f)
                    ),
                    color = RoseAiZone,
                    dashed = false
                )

                // Desktop app -> Workbench UI ("opens")
                drawArrow(Offset(w * 0.28f, 146f), Offset(w * 0.28f, 168f), CyanUiZone)

                // Workbench UI & CLI -> Session ("drives")
                drawArrow(Offset(w * 0.34f, 224f), Offset(w * 0.45f, 268f), AmberEngineZone)
                drawArrow(Offset(w * 0.50f, 146f), Offset(w * 0.52f, 268f), AmberEngineZone)

                // Session -> 5 Workflow Engine modules
                val sessBottom = 318f
                val modTop = 344f
                listOf(0.16f, 0.33f, 0.50f, 0.67f, 0.84f).forEach { xf ->
                    drawArrow(Offset(w * 0.50f, sessBottom), Offset(w * xf, modTop), AmberEngineZone)
                }

                // Session -> AI providers (dashed), Rebuild workflow, Inspection tools, Evidence ledger
                drawElbowPath(
                    points = listOf(
                        Offset(w * 0.43f, sessBottom),
                        Offset(w * 0.14f, 412f),
                        Offset(w * 0.14f, 444f)
                    ),
                    color = RoseAiZone,
                    dashed = true
                )
                drawElbowPath(
                    points = listOf(
                        Offset(w * 0.46f, sessBottom),
                        Offset(w * 0.33f, 412f),
                        Offset(w * 0.33f, 444f)
                    ),
                    color = RoseAiZone,
                    dashed = false
                )
                drawElbowPath(
                    points = listOf(
                        Offset(w * 0.54f, sessBottom),
                        Offset(w * 0.62f, 412f),
                        Offset(w * 0.62f, 444f)
                    ),
                    color = EmeraldEvidenceZone,
                    dashed = false
                )
                drawElbowPath(
                    points = listOf(
                        Offset(w * 0.58f, sessBottom),
                        Offset(w * 0.84f, 412f),
                        Offset(w * 0.84f, 444f)
                    ),
                    color = EmeraldEvidenceZone,
                    dashed = false
                )

                // Rebuild workflow -> Build checks ("checks build")
                drawArrow(Offset(w * 0.33f, 494f), Offset(w * 0.33f, 520f), RoseAiZone)

                // Inspection tools -> File analysis, Disassembly, Format parsing (dashed)
                listOf(0.56f, 0.72f, 0.88f).forEach { xf ->
                    drawLine(
                        color = EmeraldEvidenceZone,
                        start = Offset(w * 0.62f, 494f),
                        end = Offset(w * xf, 520f),
                        strokeWidth = 2.5f,
                        pathEffect = dashedEffect
                    )
                }

                // Bottom links: AI providers -> Coding agent ("calls"), Rebuild -> Coding agent ("directs")
                drawArrow(Offset(w * 0.14f, 494f), Offset(w * 0.21f, 622f), IndigoAgentAccent)
                drawArrow(Offset(w * 0.28f, 494f), Offset(w * 0.25f, 622f), IndigoAgentAccent)

                // Build checks -> Original target ("compares"), Inspection tools -> Original target ("inspects")
                drawArrow(Offset(w * 0.36f, 570f), Offset(w * 0.58f, 622f), IndigoAgentAccent)
                drawArrow(Offset(w * 0.60f, 494f), Offset(w * 0.62f, 622f), IndigoAgentAccent)
            }

            // Foreground Diagram Nodes & Zones
            Column(
                modifier = Modifier
                    .width(canvasWidth)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. User
                Surface(
                    onClick = { onSelectNode(DiagramNodeId.USER) },
                    shape = CircleShape,
                    color = IndigoAgentAccent.copy(alpha = 0.22f),
                    border = BorderStroke(
                        if (selectedNode == DiagramNodeId.USER) 2.dp else 1.2.dp,
                        IndigoAgentAccent
                    ),
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("diagram_node_user")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = "User", tint = IndigoAgentAccent, modifier = Modifier.size(18.dp))
                        Text("User", style = MaterialTheme.typography.labelSmall, color = IndigoAgentAccent, fontSize = 9.sp)
                    }
                }

                Spacer(Modifier.height(6.dp))
                EdgeTagRow("starts", "runs", "opens file")
                Spacer(Modifier.height(4.dp))

                // 2. USER INTERFACES
                ZoneShell(title = "USER INTERFACES", accent = CyanUiZone) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DiagramNodeBox(DiagramNodeId.DESKTOP_APP, selectedNode, CyanUiZone, onSelectNode, widthDp = 128)
                            Text("opens", style = MaterialTheme.typography.labelSmall, color = CyanUiZone, fontSize = 9.sp)
                            DiagramNodeBox(DiagramNodeId.WORKBENCH_UI, selectedNode, CyanUiZone, onSelectNode, widthDp = 128)
                        }
                        DiagramNodeBox(DiagramNodeId.CLI, selectedNode, CyanUiZone, onSelectNode, widthDp = 112)
                        DiagramNodeBox(DiagramNodeId.BROWSER_VIEWER, selectedNode, CyanUiZone, onSelectNode, widthDp = 132)
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("drives", style = MaterialTheme.typography.labelSmall, color = AmberEngineZone, fontSize = 9.sp)
                Spacer(Modifier.height(4.dp))

                // 3. WORKFLOW ENGINE
                ZoneShell(title = "WORKFLOW ENGINE", accent = AmberEngineZone) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiagramNodeBox(DiagramNodeId.SESSION, selectedNode, AmberEngineZone, onSelectNode, widthDp = 148)
                        EdgeTagRow("manages", "uses · uses · uses", "dispatches")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DiagramNodeBox(DiagramNodeId.TARGET_MGMT, selectedNode, AmberEngineZone, onSelectNode, modifier = Modifier.weight(1f))
                            DiagramNodeBox(DiagramNodeId.PROJECT_STATE, selectedNode, AmberEngineZone, onSelectNode, modifier = Modifier.weight(1f))
                            DiagramNodeBox(DiagramNodeId.WORKSPACE, selectedNode, AmberEngineZone, onSelectNode, modifier = Modifier.weight(1f))
                            DiagramNodeBox(DiagramNodeId.SETTINGS, selectedNode, AmberEngineZone, onSelectNode, modifier = Modifier.weight(1f))
                            DiagramNodeBox(DiagramNodeId.TOOL_REGISTRY, selectedNode, AmberEngineZone, onSelectNode, modifier = Modifier.weight(1f))
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                EdgeTagRow("requests changes · uses", "coordinates", "invokes · records")
                Spacer(Modifier.height(4.dp))

                // 4. AI AND RECONSTRUCTION + INSPECTION AND EVIDENCE
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ZoneShell(
                        title = "AI AND RECONSTRUCTION",
                        accent = RoseAiZone,
                        modifier = Modifier.weight(0.45f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DiagramNodeBox(DiagramNodeId.AI_PROVIDERS, selectedNode, RoseAiZone, onSelectNode, modifier = Modifier.weight(1f))
                                DiagramNodeBox(DiagramNodeId.REBUILD_WORKFLOW, selectedNode, RoseAiZone, onSelectNode, modifier = Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("checks build", style = MaterialTheme.typography.labelSmall, color = RoseAiZone, fontSize = 9.sp)
                                    DiagramNodeBox(DiagramNodeId.BUILD_CHECKS, selectedNode, RoseAiZone, onSelectNode, widthDp = 128)
                                }
                            }
                        }
                    }

                    ZoneShell(
                        title = "INSPECTION AND EVIDENCE",
                        accent = EmeraldEvidenceZone,
                        modifier = Modifier.weight(0.55f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DiagramNodeBox(DiagramNodeId.INSPECTION_TOOLS, selectedNode, EmeraldEvidenceZone, onSelectNode, modifier = Modifier.weight(1f))
                                DiagramNodeBox(DiagramNodeId.EVIDENCE_LEDGER, selectedNode, EmeraldEvidenceZone, onSelectNode, modifier = Modifier.weight(1f))
                            }
                            EdgeTagRow("analyzes", "disassembles", "parses")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DiagramNodeBox(DiagramNodeId.FILE_ANALYSIS, selectedNode, EmeraldEvidenceZone, onSelectNode, modifier = Modifier.weight(1f))
                                DiagramNodeBox(DiagramNodeId.DISASSEMBLY, selectedNode, EmeraldEvidenceZone, onSelectNode, modifier = Modifier.weight(1f))
                                DiagramNodeBox(DiagramNodeId.FORMAT_PARSING, selectedNode, EmeraldEvidenceZone, onSelectNode, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                EdgeTagRow("calls · directs", "compares", "inspects")
                Spacer(Modifier.height(4.dp))

                // 5. Coding agent & Original target
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    DiagramNodeBox(DiagramNodeId.CODING_AGENT, selectedNode, IndigoAgentAccent, onSelectNode, widthDp = 160)
                    DiagramNodeBox(DiagramNodeId.ORIGINAL_TARGET, selectedNode, IndigoAgentAccent, onSelectNode, widthDp = 160)
                }
            }
        }
    }
}

@Composable
private fun EdgeTagRow(left: String, center: String, right: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(left, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
        Text(center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
        Text(right, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
    }
}

@Composable
private fun ZoneShell(
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
private fun DiagramNodeBox(
    node: DiagramNodeId,
    selectedNode: DiagramNodeId,
    accent: Color,
    onSelect: (DiagramNodeId) -> Unit,
    modifier: Modifier = Modifier,
    widthDp: Int? = null
) {
    val isSelected = selectedNode == node
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) accent.copy(alpha = 0.26f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.8.dp else 1.dp,
            color = if (isSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
        ),
        shadowElevation = if (isSelected) 4.dp else 1.dp,
        modifier = modifier
            .then(if (widthDp != null) Modifier.width(widthDp.dp) else Modifier)
            .clickable { onSelect(node) }
            .testTag("diagram_node_${node.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = node.title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = node.moduleFile,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun DrawScope.drawArrow(start: Offset, end: Offset, color: Color) {
    drawLine(color = color, start = start, end = end, strokeWidth = 2.4f)
    val head = Path().apply {
        moveTo(end.x, end.y)
        lineTo(end.x - 6f, end.y - 9f)
        lineTo(end.x + 6f, end.y - 9f)
        close()
    }
    drawPath(head, color = color)
}

private fun DrawScope.drawElbowPath(points: List<Offset>, color: Color, dashed: Boolean) {
    val pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null
    for (i in 0 until points.lastIndex) {
        drawLine(
            color = color,
            start = points[i],
            end = points[i + 1],
            strokeWidth = 2.4f,
            pathEffect = pathEffect
        )
    }
    val last = points.last()
    val head = Path().apply {
        moveTo(last.x, last.y)
        lineTo(last.x - 6f, last.y - 8f)
        lineTo(last.x + 6f, last.y - 8f)
        close()
    }
    drawPath(head, color = color)
}
