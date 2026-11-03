# Rebuilds TechnomancerDev's Gaia workspace on Windows from a fresh clone (CLAUDE.md, "Restoring the workspace").
# Nothing here is read by the app, the build or sergio-nnz's setup: it only writes files outside the repo,
# plus the ignored files `pico-cli setup` and the venv make.
#
#   git clone https://github.com/UayBalam-Studios/pico-gaia-spatial.git <workspace>\Repo\pico-gaia-spatial
#   powershell -ExecutionPolicy Bypass -File <workspace>\Repo\pico-gaia-spatial\tools\workspace\setup_workspace.ps1 [-PicoSetup] [-PythonVenv]
param(
    [string]$Repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path,
    [string]$Workspace = '',
    [int]$BlenderPort = 9878,
    [string]$BlenderPath = 'C:\Program Files\Blender Foundation\Blender 5.2\blender.exe',
    [string]$Python = 'python3.11',
    [switch]$PicoSetup,
    [switch]$PythonVenv
)
$ErrorActionPreference = 'Stop'
if (-not $Workspace) { $Workspace = (Resolve-Path (Join-Path $Repo '..\..')).Path }
$utf8 = New-Object System.Text.UTF8Encoding $false  # Claude Code's JSON reader rejects a BOM

function Write-Text([string]$Path, [string]$Text) {
    [System.IO.File]::WriteAllText($Path, $Text.Replace("`r`n", "`n"), $utf8)
    Write-Host "wrote $Path"
}

# 1. CLAUDE.md: the workspace shares the repo's CLAUDE.md, so sessions started in the workspace load it.
$root = $Workspace.TrimEnd('\') + '\'
$repoRef = if ($Repo.StartsWith($root, [StringComparison]::OrdinalIgnoreCase)) { $Repo.Substring($root.Length) } else { $Repo }
Write-Text (Join-Path $Workspace 'CLAUDE.md') @"
@$($repoRef.Replace('\', '/'))/CLAUDE.md
"@

# 2. .mcp.json: the PICO servers start inside the repo, so they read its spatial setup instead of the
#    global unity one; Blender talks to the bridge on Gaia's own port.
$repoJson = $Repo.Replace('\', '\\')
$blenderJson = $BlenderPath.Replace('\', '\\')
Write-Text (Join-Path $Workspace '.mcp.json') @"
{
  "mcpServers": {
    "pico-dev-knowledge": {
      "command": "cmd",
      "args": [
        "/c",
        "cd /d $repoJson && pico-cli knowledge:server"
      ],
      "startup_timeout_sec": 60
    },
    "pico-spatial-editor": {
      "command": "cmd",
      "args": [
        "/c",
        "cd /d $repoJson && pico-cli editor:bootstrap"
      ],
      "startup_timeout_sec": 60
    },
    "blender": {
      "command": "uvx",
      "args": [
        "--python",
        "3.14",
        "--from",
        "git+https://projects.blender.org/lab/blender_mcp.git@v1.0.3#subdirectory=mcp",
        "blender-mcp"
      ],
      "env": {
        "BLENDER_PATH": "$blenderJson",
        "BLENDER_MCP_PORT": "$BlenderPort"
      },
      "startup_timeout_sec": 120
    }
  }
}
"@

# 3. Optional: the project-local PICO setup. It writes only ignored files, but it rewrites the tracked
#    CLAUDE.md, .mcp.json and PICO-*.AGENTS.md with LF endings; those are restored when that's all that changed.
#    It also updates the graphify tool other PICO projects on this machine share.
if ($PicoSetup) {
    Push-Location $Repo
    try {
        & pico-cli setup --agent-tool claude-code --platform spatial --region us --scope local --project $Repo --yes
        if ($LASTEXITCODE -ne 0) { throw "pico-cli setup exited $LASTEXITCODE" }
        foreach ($f in 'CLAUDE.md', '.mcp.json', 'PICO-SPATIAL-AGENTIC-TOOLS.AGENTS.md', 'PICO-GENERAL-AGENTIC-TOOLS.AGENTS.md') {
            & git diff --quiet --ignore-all-space --ignore-cr-at-eol -- $f
            if ($LASTEXITCODE -eq 0) { & git restore -- $f } else { Write-Warning "$f has real changes after setup; left as is" }
        }
    } finally { Pop-Location }
}

# 4. The PICO skills: a junction, so sessions started in the workspace see the repo's skills.
$skills = Join-Path $Repo '.claude\skills'
$link = Join-Path $Workspace '.claude\skills'
if (Test-Path $skills) {
    New-Item -ItemType Directory -Force (Join-Path $Workspace '.claude') | Out-Null
    if (-not (Test-Path $link)) {
        New-Item -ItemType Junction -Path $link -Target $skills | Out-Null
        Write-Host "linked $link -> $skills"
    }
} else {
    Write-Warning "no $skills yet: rerun with -PicoSetup to get the PICO skills"
}

# 5. Optional: Pillow for tools/gen_models.py, in the git-ignored tools\.venv.
if ($PythonVenv) {
    $venv = Join-Path $Repo 'tools\.venv'
    if (-not (Test-Path $venv)) { & $Python -m venv $venv }
    & (Join-Path $venv 'Scripts\pip.exe') install -r (Join-Path $Repo 'tools\requirements.txt')
}

Write-Host ''
Write-Host 'Next:'
Write-Host "  Blender:  & '$BlenderPath' --python '$Repo\tools\blender\blender_bridge.py' -- --port $BlenderPort"
Write-Host "  Claude:   start sessions in $Workspace and approve its MCP servers once"
