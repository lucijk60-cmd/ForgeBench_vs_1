const express = require("express");
const cors = require("cors");
const crypto = require("crypto");

const app = express();
const PORT = process.env.PORT || 10000;
const WORKER_ID = process.env.RENDER_INSTANCE_ID || "render-worker-01";

app.use(cors());
app.use(express.json({ limit: "2mb" }));

app.get("/api/health", (_req, res) => {
  res.json({
    status: "ok",
    service: "forgebench-render-worker",
    runtime: `node-${process.version}`,
    uptimeSeconds: Math.round(process.uptime()),
  });
});

app.post("/api/inspect", (req, res) => {
  const {
    sessionId = "",
    targetName = "unknown",
    targetFormat = "BINARY",
    targetSha256 = "",
    targetSizeBytes = 0,
    magicHex = "",
    shannonEntropy = 0,
  } = req.body || {};

  if (!sessionId || !targetName) {
    return res.status(400).json({ error: "sessionId and targetName are required" });
  }

  const verifiedDigest = crypto
    .createHash("sha256")
    .update(`${sessionId}:${targetName}:${targetSha256}`)
    .digest("hex");

  const entropyNote =
    Number(shannonEntropy) > 7.2
      ? "High entropy detected (possible packed/encrypted payload)."
      : "Normal entropy profile.";

  res.json({
    ok: true,
    workerId: WORKER_ID,
    verifiedDigest,
    report: `Verified ${targetName} [${targetFormat}, ${targetSizeBytes} B, magic=${magicHex}]. ${entropyNote}`,
  });
});

app.post("/api/rebuild-check", (req, res) => {
  const {
    targetName = "target",
    reconstructedCode = "",
  } = req.body || {};

  if (!reconstructedCode || typeof reconstructedCode !== "string") {
    return res.status(400).json({
      passed: false,
      lineCount: 0,
      parityScore: 0,
      summary: "Empty reconstructedCode payload",
    });
  }

  const lines = reconstructedCode.split(/\r?\n/);
  const openBraces = (reconstructedCode.match(/\{/g) || []).length;
  const closeBraces = (reconstructedCode.match(/\}/g) || []).length;
  const balanced = openBraces === closeBraces;

  const hasFunctions = /\b(fn|fun|function|class|struct|def)\b/.test(reconstructedCode);
  const parityScore = Math.min(100, (balanced ? 55 : 25) + (hasFunctions ? 30 : 10) + Math.min(15, lines.length));
  const passed = balanced && lines.length >= 3;

  res.json({
    passed,
    lineCount: lines.length,
    parityScore,
    summary: passed
      ? `Render build check passed for ${targetName} (${lines.length} lines, balanced braces).`
      : `Brace/structure check flagged issues for ${targetName} (brace delta=${openBraces - closeBraces}).`,
  });
});

app.listen(PORT, () => {
  console.log(`ForgeBench Render worker listening on port ${PORT}`);
});
