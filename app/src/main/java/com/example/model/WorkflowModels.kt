package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TargetFormat(val wireName: String, val displayLabel: String) {
    ELF64("ELF64", "ELF 64-bit"),
    PE32_PLUS("PE32+", "PE32+ / COFF"),
    APK_DEX("APK_DEX", "APK / DEX"),
    MACH_O("MACH_O", "Mach-O"),
    WASM("WASM", "WebAssembly"),
    RUST_SRC("RUST_SRC", "Rust Source"),
    JSON("JSON", "JSON Spec"),
    TEXT("TEXT", "Source / Text"),
    BINARY("BINARY", "Raw Binary");

    companion object {
        fun fromWire(raw: String?): TargetFormat =
            entries.firstOrNull { it.wireName == raw || it.name == raw } ?: BINARY
    }
}

enum class ProjectPhase(val wireName: String, val label: String) {
    IDLE("IDLE", "Idle"),
    INSPECTING("INSPECTING", "Inspecting"),
    RECONSTRUCTING("RECONSTRUCTING", "Rebuilding"),
    CHECKING("CHECKING", "Build Checks"),
    VERIFIED("VERIFIED", "Verified"),
    FAILED("FAILED", "Check Failed");

    companion object {
        fun fromWire(raw: String?): ProjectPhase =
            entries.firstOrNull { it.wireName == raw || it.name == raw } ?: IDLE
    }
}

enum class BuildCheckStatus(val wireName: String, val label: String) {
    PENDING("PENDING", "Pending"),
    PASSED("PASSED", "Passed"),
    FAILED("FAILED", "Failed");

    companion object {
        fun fromWire(raw: String?): BuildCheckStatus =
            entries.firstOrNull { it.wireName == raw || it.name == raw } ?: PENDING
    }
}

enum class EvidenceCategory(val wireName: String, val label: String) {
    FORMAT_PARSE("FORMAT_PARSE", "Format Parse"),
    FILE_ANALYSIS("FILE_ANALYSIS", "File Analysis"),
    DISASSEMBLY("DISASSEMBLY", "Disassembly"),
    AI_REBUILD("AI_REBUILD", "AI Rebuild"),
    BUILD_CHECK("BUILD_CHECK", "Build Check"),
    CLI_DISPATCH("CLI_DISPATCH", "CLI Dispatch"),
    RENDER_SYNC("RENDER_SYNC", "Render Worker");

    companion object {
        fun fromWire(raw: String?): EvidenceCategory =
            entries.firstOrNull { it.wireName == raw || it.name == raw } ?: FILE_ANALYSIS
    }
}

enum class EvidenceSeverity(val wireName: String) {
    INFO("INFO"),
    PASS("PASS"),
    WARN("WARN"),
    FAIL("FAIL");

    companion object {
        fun fromWire(raw: String?): EvidenceSeverity =
            entries.firstOrNull { it.wireName == raw || it.name == raw } ?: INFO
    }
}

@Keep
@IgnoreExtraProperties
data class WorkflowSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Session",
    val targetName: String = "target.bin",
    val targetFormat: String = TargetFormat.BINARY.wireName,
    val targetSha256: String = "",
    val targetSizeBytes: Long = 0L,
    val projectPhase: String = ProjectPhase.IDLE.wireName,
    val workspaceLabel: String = "workspace/default",
    val activeTool: String = "deep.rs",
    val summary: String = "",
    val reconstructedCode: String = "",
    val buildCheckStatus: String = BuildCheckStatus.PENDING.wireName,
    val buildCheckReport: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedFormat: TargetFormat get() = TargetFormat.fromWire(targetFormat)
    val parsedPhase: ProjectPhase get() = ProjectPhase.fromWire(projectPhase)
    val parsedBuildStatus: BuildCheckStatus get() = BuildCheckStatus.fromWire(buildCheckStatus)
}

@Keep
@IgnoreExtraProperties
data class EvidenceEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val toolModule: String = "deep.rs",
    val category: String = EvidenceCategory.FILE_ANALYSIS.wireName,
    val title: String = "",
    val detail: String = "",
    val digest: String = "",
    val severity: String = EvidenceSeverity.INFO.wireName,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: EvidenceCategory get() = EvidenceCategory.fromWire(category)
    val parsedSeverity: EvidenceSeverity get() = EvidenceSeverity.fromWire(severity)
}

@Keep
@IgnoreExtraProperties
data class WorkbenchSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val preferredModel: String = "gemini-4-hydrogen",
    val thinkingDepth: String = "LOW",
    val renderBackendUrl: String = "",
    val githubRepoSlug: String = "",
    val autoRecordEvidence: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DisassemblyLine(
    val offsetHex: String,
    val bytesHex: String,
    val mnemonic: String,
    val operands: String,
    val annotation: String
)

data class TargetInspectionResult(
    val targetName: String,
    val format: TargetFormat,
    val sizeBytes: Long,
    val sha256: String,
    val magicHex: String,
    val headerSummary: String,
    val shannonEntropy: Double,
    val printableStrings: List<String>,
    val hexPreview: String,
    val disassembly: List<DisassemblyLine>,
    val rawExcerpt: String
)

data class CliLine(
    val id: Long,
    val prompt: String,
    val output: String,
    val isError: Boolean = false
)

data class ToolDescriptor(
    val moduleName: String,
    val title: String,
    val zone: String,
    val description: String
)

enum class WorkbenchDestination(val route: String, val label: String) {
    WORKBENCH("workbench", "Workbench"),
    INSPECT("inspect", "Inspect"),
    REBUILD("rebuild", "Rebuild"),
    CLI_LEDGER("cli_ledger", "CLI & Ledger"),
    SETTINGS("settings", "CI & Cloud")
}

enum class DiagramNodeId(val title: String, val moduleFile: String, val zone: String) {
    USER("User", "actor", "USER"),
    DESKTOP_APP("Desktop app", "main.rs", "UI"),
    CLI("CLI", "main.rs", "UI"),
    BROWSER_VIEWER("Browser viewer", "viewer.rs", "UI"),
    WORKBENCH_UI("Workbench UI", "lib.rs", "UI"),
    SESSION("Session", "session.rs", "ENGINE"),
    TARGET_MGMT("Target management", "target.rs", "ENGINE"),
    PROJECT_STATE("Project state", "project.rs", "ENGINE"),
    WORKSPACE("Workspace", "workspace.rs", "ENGINE"),
    SETTINGS("Settings", "settings.rs", "ENGINE"),
    TOOL_REGISTRY("Tool registry", "tool.rs", "ENGINE"),
    AI_PROVIDERS("AI providers", "providers.rs", "AI"),
    REBUILD_WORKFLOW("Rebuild workflow", "mod.rs", "AI"),
    BUILD_CHECKS("Build checks", "testing.rs", "AI"),
    CODING_AGENT("Coding agent", "agent", "AI"),
    INSPECTION_TOOLS("Inspection tools", "deep.rs", "EVIDENCE"),
    EVIDENCE_LEDGER("Evidence ledger", "lib.rs", "EVIDENCE"),
    FILE_ANALYSIS("File analysis", "native.rs", "EVIDENCE"),
    DISASSEMBLY("Disassembly", "program.rs", "EVIDENCE"),
    FORMAT_PARSING("Format parsing", "verify.rs", "EVIDENCE"),
    ORIGINAL_TARGET("Original target", "artifact", "EVIDENCE")
}
