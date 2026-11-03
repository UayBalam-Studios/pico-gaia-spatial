# Shared context: checks (2026-11-03, TechnomancerDev's Windows machine)

## Only additions to tracked files
`git diff --numstat origin/main` (1a4a78e), before committing:

```
148	0	CLAUDE.md
17	0	docs/PROGRESS.md
5	0	docs/maintenance.md
```

No line was removed or changed. The rest is new files: `docs/assets/tripo-pipeline.md`, `tools/workspace/setup_workspace.ps1`, `tools/blender/blender_bridge.py` and this file.

## tools/workspace/setup_workspace.ps1
- **Run.** Ran into a scratch folder with `-Repo <main clone> -Workspace <scratch>`. It exited 0, wrote `CLAUDE.md` and `.mcp.json`, and linked `.claude\skills` to the main clone's skills.
- **`.mcp.json`.** Parsed with Python's `json`, it equals the hand-made `08_Gaia\.mcp.json`. The file has no BOM.
- **Import line.** For the real layout (`-Workspace 08_Gaia`), the script writes `@Repo/pico-gaia-spatial/CLAUDE.md`. A repo outside the workspace gets an absolute import.
- **Clean-up.** The test junction was removed with `rmdir`, and the main clone's skills were still there afterwards.
- **Not run:** `-PicoSetup` and `-PythonVenv`. The main clone already has both, and setup updates a tool other PICO projects share.
- **The servers it configures load.** A session started in `08_Gaia` with this `.mcp.json` connected `blender`, `pico-dev-knowledge` and `pico-spatial-editor`.

## tools/blender/blender_bridge.py
`blender.exe --python tools\blender\blender_bridge.py -- --port 9878`:
- Blender 5.2.3 LTS listened on 9878 within the first few seconds, and nothing listened on 9876, the extension's default and the port Neon Marimba and Roblox use.
- A null-delimited `{"type": "execute", ...}` request on 9878 answered `{"status": "ok", "result": {"blender": "5.2.3 LTS", "scene": "Scene"}}`.
- Blender was closed after the check.

## Not run
- **Gradle:** no code, asset or build file changed.
- **The emulator and the headset:** nothing in the app changed.
