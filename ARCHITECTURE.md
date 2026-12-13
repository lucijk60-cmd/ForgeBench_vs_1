# lm ai — Architecture & Module Map

**lm ai** implements the 4-layer inspection, evidence ledger, and AI reconstruction workbench architecture in Kotlin (Jetpack Compose + Firebase) with an optional Node.js/Express Render.com worker and GitHub Actions CI.

## System Flowchart

```mermaid
flowchart TD
    User(("User"))
    User -->|starts| DesktopApp["Desktop / Android App (MainActivity.kt)"]
    User -->|runs| CLI["CLI (CliDispatcher.kt)"]
    User -->|opens file| BrowserViewer["Browser / Hex Viewer (InspectTabScreen.kt)"]
    User -->|requests changes| RebuildWorkflow["Rebuild Workflow (ReconstructionModules.kt)"]
    DesktopApp -->|opens| WorkbenchUI["Workbench UI (WorkbenchTabScreen.kt)"]

    WorkbenchUI -->|drives| Session["Session (SessionEngine)"]
    CLI -->|drives| Session

    subgraph WORKFLOW_ENGINE["WORKFLOW ENGINE"]
        Session -->|manages| TargetMgmt["Target management (TargetManager)"]
        Session -->|uses| ProjectState["Project state (ProjectStateManager)"]
        Session -->|uses| Workspace["Workspace (WorkspaceManager)"]
        Session -->|uses| Settings["Settings (SettingsManager)"]
        Session -->|dispatches| ToolRegistry["Tool registry (ToolRegistry)"]
    end

    Session -.->|uses| AiProviders["AI providers (AiProviders / Firebase AI)"]
    Session -->|coordinates| RebuildWorkflow
    Session -->|invokes| InspectionTools["Inspection tools (InspectionTools)"]
    Session -->|records| EvidenceLedger["Evidence ledger (EvidenceLedger / Firestore)"]

    subgraph AI_AND_RECONSTRUCTION["AI AND RECONSTRUCTION"]
        AiProviders -->|calls| CodingAgent["Coding agent (CodingAgent)"]
        RebuildWorkflow -->|checks build| BuildChecks["Build checks (BuildChecks)"]
        RebuildWorkflow -->|directs| CodingAgent
    end

    subgraph INSPECTION_AND_EVIDENCE["INSPECTION AND EVIDENCE"]
        InspectionTools -.->|analyzes| FileAnalysis["File analysis (FileAnalysis)"]
        InspectionTools -.->|disassembles| Disassembly["Disassembly (DisassemblyEngine)"]
        InspectionTools -.->|parses| FormatParsing["Format parsing (FormatParser)"]
    end

    BuildChecks -->|compares| OriginalTarget["Original target (OriginalTarget)"]
    InspectionTools -->|inspects| OriginalTarget

    Session -.->|optional remote check| RenderWorker["Render Worker (backend-render/server.js)"]
```
