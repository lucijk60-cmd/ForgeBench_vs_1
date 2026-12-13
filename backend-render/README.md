# lm ai Render.com Worker & GitHub Actions CI

## 1. Deploy Backend Worker to Render.com
1. Push this repository (`lucijk60-cmd/forgebench_vs_1`) to GitHub.
2. In Render.com, select **New -> Blueprint** (or **New -> Web Service** with root directory `backend-render`).
3. Render automatically reads `render.yaml`, runs `npm install`, and starts `server.js`.
4. Copy your deployed HTTPS URL (e.g. `https://lm-ai-render-worker.onrender.com`) into lm ai's **CI & Cloud -> Render.com Backend URL** field and tap **Save Settings** -> **Ping Render**.

## 2. GitHub Actions APK Build
- Workflow file: `.github/workflows/android-ci.yml`
- Automatically runs `./gradlew :app:testDebugUnitTest` and `./gradlew :app:assembleDebug` on every push to `main`/`master` and uploads `forgebench-debug-apk`.
