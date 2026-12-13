package com.example.engine

import com.example.model.EvidenceEntry
import com.example.model.TargetInspectionResult
import com.example.model.WorkflowSession

sealed interface CliAction {
    data class Output(val text: String, val isError: Boolean = false) : CliAction
    data object RunInspect : CliAction
    data object RunBuildCheck : CliAction
    data class RunRebuild(val instruction: String) : CliAction
    data object PingRender : CliAction
}

object CliDispatcher {
    fun dispatch(
        rawInput: String,
        activeSession: WorkflowSession?,
        inspection: TargetInspectionResult?,
        evidenceCount: Int
    ): CliAction {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return CliAction.Output("Type 'help' for available Workflow Engine commands.")

        val parts = trimmed.split(Regex("\\s+"), limit = 2)
        val cmd = parts[0].lowercase()
        val arg = parts.getOrNull(1).orEmpty().trim()

        return when (cmd) {
            "help", "?" -> CliAction.Output(
                """
                ForgeBench CLI (main.rs -> session.rs -> tool.rs)
                Commands:
                  status              Show active WorkflowSession & ProjectState
                  tools               List registered modules in tool.rs
                  inspect             Invoke deep.rs + native.rs + verify.rs
                  parse               Print format parsing header (verify.rs)
                  disasm              Print decoded instruction offsets (program.rs)
                  rebuild <prompt>    Dispatch AI reconstruction via providers.rs + mod.rs
                  check               Run build checks (testing.rs) vs Original target
                  ledger              Show Evidence Ledger entry count
                  render-ping         Check optional Render.com backend bridge
                """.trimIndent()
            )
            "status" -> {
                if (activeSession == null) {
                    CliAction.Output("No active session selected. Create or pick a session first.", isError = true)
                } else {
                    CliAction.Output(
                        "session=${activeSession.name} | phase=${activeSession.projectPhase} | " +
                            "target=${activeSession.targetName} (${activeSession.targetFormat}) | " +
                            "buildCheck=${activeSession.buildCheckStatus}"
                    )
                }
            }
            "tools" -> {
                val listing = InspectionEngine.toolRegistry.joinToString("\n") {
                    "  [${it.moduleName}] ${it.title} — ${it.description}"
                }
                CliAction.Output("Tool Registry (tool.rs):\n$listing")
            }
            "inspect" -> CliAction.RunInspect
            "parse" -> {
                if (inspection == null) {
                    CliAction.Output("No inspection buffer loaded. Run 'inspect' or load a file first.", isError = true)
                } else {
                    CliAction.Output(
                        "verify.rs -> format=${inspection.format.wireName}, magic=[${inspection.magicHex}], " +
                            "sha256=${inspection.sha256.take(16)}..., summary=${inspection.headerSummary}"
                    )
                }
            }
            "disasm" -> {
                if (inspection == null || inspection.disassembly.isEmpty()) {
                    CliAction.Output("No disassembly buffer available. Run 'inspect' first.", isError = true)
                } else {
                    val preview = inspection.disassembly.take(8).joinToString("\n") {
                        "  ${it.offsetHex}  ${it.bytesHex.padEnd(12)}  ${it.mnemonic.padEnd(10)} ${it.operands}"
                    }
                    CliAction.Output("program.rs disassembly (first 8 rows):\n$preview")
                }
            }
            "rebuild" -> {
                val prompt = arg.ifBlank { "Reconstruct clean modular source code and highlight security risks." }
                CliAction.RunRebuild(prompt)
            }
            "check" -> CliAction.RunBuildCheck
            "ledger" -> CliAction.Output("Evidence Ledger (lib.rs): $evidenceCount verified records synced with Firestore.")
            "render-ping" -> CliAction.PingRender
            else -> CliAction.Output("Unknown command '$cmd'. Type 'help' to see supported commands.", isError = true)
        }
    }
}
