package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.WorkbenchSettings
import com.example.ui.UiState
import com.example.ui.theme.AmberEngineZone
import com.example.ui.theme.CyanUiZone
import com.example.ui.theme.EmeraldEvidenceZone

@Composable
fun SettingsTabScreen(
    userEmail: String,
    settingsState: UiState<WorkbenchSettings>,
    renderStatus: String,
    onSaveSettings: (
        preferredModel: String,
        thinkingDepth: String,
        renderBackendUrl: String,
        githubRepoSlug: String,
        autoRecordEvidence: Boolean
    ) -> Unit,
    onPingRender: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val loaded = (settingsState as? UiState.Success)?.data

    var preferredModel by remember { mutableStateOf("gemini-4-hydrogen") }
    var thinkingDepth by remember { mutableStateOf("LOW") }
    var renderUrl by remember { mutableStateOf("") }
    var githubRepo by remember { mutableStateOf("lucijk60-cmd/forgebench_vs_1") }
    var autoRecord by remember { mutableStateOf(true) }

    LaunchedEffect(loaded) {
        if (loaded != null) {
            preferredModel = loaded.preferredModel
            thinkingDepth = loaded.thinkingDepth
            renderUrl = loaded.renderBackendUrl
            githubRepo = loaded.githubRepoSlug.ifBlank { "lucijk60-cmd/forgebench_vs_1" }
            autoRecord = loaded.autoRecordEvidence
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        // Account Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Signed-in Developer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = userEmail.ifBlank { "Google Account" },
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanUiZone
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out")
                }
            }
        }

        // Settings Form (settings.rs)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, AmberEngineZone.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Workflow Settings (settings.rs)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Text("AI Provider Model (Firebase AI Logic)", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = preferredModel == "gemini-4-hydrogen",
                        onClick = {
                            preferredModel = "gemini-4-hydrogen"
                            thinkingDepth = "LOW"
                        },
                        label = { Text("Gemini 4 Hydrogen") }
                    )
                    FilterChip(
                        selected = preferredModel == "gemini-3.5-flash-lite",
                        onClick = {
                            preferredModel = "gemini-3.5-flash-lite"
                            thinkingDepth = "MINIMAL"
                        },
                        label = { Text("Flash-Lite") }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-record Evidence Ledger", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Append every inspection, rebuild, and build check to Firestore.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = autoRecord,
                        onCheckedChange = { autoRecord = it }
                    )
                }

                OutlinedTextField(
                    value = renderUrl,
                    onValueChange = { renderUrl = it },
                    label = { Text("Render.com Backend URL (optional)") },
                    placeholder = { Text("https://lm-ai-render-worker.onrender.com") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Dns, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("render_url_input")
                )

                OutlinedTextField(
                    value = githubRepo,
                    onValueChange = { githubRepo = it },
                    label = { Text("GitHub Repository (owner/repo)") },
                    placeholder = { Text("lucijk60-cmd/forgebench_vs_1") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Code, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("github_repo_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveSettings(preferredModel, thinkingDepth, renderUrl, githubRepo, autoRecord)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_settings_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Settings")
                    }

                    OutlinedButton(
                        onClick = onPingRender,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ping_render_button")
                    ) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ping Render")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Render Worker Status: $renderStatus",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldEvidenceZone,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        // GitHub Actions & Render Deployment Info Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("GitHub Actions CI & Render Backend", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "• .github/workflows/android-ci.yml builds Debug APKs and runs unit tests on push.\n" +
                        "• backend-render/server.js exposes /api/health, /api/inspect, and /api/rebuild-check for Render.com.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val cleanSlug = githubRepo.trim().ifBlank { "lucijk60-cmd/forgebench_vs_1" }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/$cleanSlug/actions")
                        )
                        // No browser installed would otherwise crash with ActivityNotFoundException.
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_github_actions_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open GitHub Actions", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open GitHub Actions ($cleanSlug)")
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
