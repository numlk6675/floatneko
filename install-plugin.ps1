param(
  [string]$PluginTarget = (Join-Path $env:USERPROFILE '.gemini\config\plugins\floatneko')
)

$ErrorActionPreference = 'Stop'
$sourcePlugin = Join-Path $PSScriptRoot 'plugin'
if (-not (Test-Path -LiteralPath (Join-Path $sourcePlugin 'plugin.json'))) {
  throw "Cannot find plugin directory next to install script: $sourcePlugin"
}

# 1. Resolve Node.js and verify >= 22.13 with unflagged node:sqlite support
$nodeCmd = Get-Command node.exe -ErrorAction SilentlyContinue
if (-not $nodeCmd) { $nodeCmd = Get-Command node -ErrorAction SilentlyContinue }
$npmCmd = Get-Command npm.cmd -ErrorAction SilentlyContinue
if (-not $npmCmd) { $npmCmd = Get-Command npm -ErrorAction SilentlyContinue }

if (-not $nodeCmd -or -not $npmCmd) {
  throw "Node.js 22.13+ (LTS) and npm are required in PATH. Download from https://nodejs.org/ and reopen PowerShell."
}

$nodeExe = $nodeCmd.Source
$nodeVersion = (& $nodeExe -v).Trim()
Write-Host ("Detected Node.js: $nodeVersion ($nodeExe)") -ForegroundColor DarkGray

& $nodeExe -e "import('node:sqlite').then(m => { if (!m.DatabaseSync) process.exit(2); }).catch(() => process.exit(3))"
if ($LASTEXITCODE -ne 0) {
  throw "Your Node.js ($nodeVersion) does not support built-in 'node:sqlite' without flags. Please upgrade to Node.js 22.13+ (LTS) from https://nodejs.org/ and re-run this script."
}

$legacyPlugin = Join-Path $env:USERPROFILE '.gemini\config\plugins\antigravity-mobile'
if (Test-Path -LiteralPath $legacyPlugin) {
  Write-Host "Notice: Legacy plugin detected at $legacyPlugin. Please disable or remove it in Antigravity Plugins to avoid port 8787 conflicts." -ForegroundColor Yellow
}

# 2. Cleanly copy plugin files (preserving gateway/node_modules if reinstalling, avoiding Copy-Item nesting)
Write-Host "Installing FloatNeko v0.9.2 plugin to $PluginTarget ..." -ForegroundColor Cyan
New-Item -ItemType Directory -Force -Path $PluginTarget | Out-Null

$sourceFiles = Get-ChildItem -LiteralPath $sourcePlugin -Recurse -File | Where-Object {
  $_.FullName -notmatch '\\node_modules\\'
}
foreach ($file in $sourceFiles) {
  $rel = $file.FullName.Substring($sourcePlugin.Length).TrimStart('\', '/')
  $destFile = Join-Path $PluginTarget $rel
  $destParent = Split-Path -Parent $destFile
  if (-not (Test-Path -LiteralPath $destParent)) {
    New-Item -ItemType Directory -Force -Path $destParent | Out-Null
  }
  Copy-Item -LiteralPath $file.FullName -Destination $destFile -Force
}

# 3. Bind installed sidecar.json to the verified absolute node.exe path so GUI launch never fails on PATH
$installedSidecarJson = Join-Path $PluginTarget 'sidecars\launcher\sidecar.json'
if (Test-Path -LiteralPath $installedSidecarJson) {
  $scObj = Get-Content -LiteralPath $installedSidecarJson -Raw -Encoding UTF8 | ConvertFrom-Json
  $scObj.command = $nodeExe
  $jsonText = $scObj | ConvertTo-Json -Depth 10
  [System.IO.File]::WriteAllText($installedSidecarJson, $jsonText + "`n", [System.Text.UTF8Encoding]::new($false))
}

# 4. Install production gateway dependencies via npm.cmd (avoids npm.ps1 execution policy issues)
$gatewayDir = Join-Path $PluginTarget 'gateway'
Write-Host 'Installing FloatNeko gateway Node.js dependencies...' -ForegroundColor Cyan
Push-Location -LiteralPath $gatewayDir
try {
  & $npmCmd.Source install --omit=dev --no-audit --no-fund
  if ($LASTEXITCODE -ne 0) {
    throw "npm install failed with exit code $LASTEXITCODE"
  }
} finally {
  Pop-Location
}

if (-not (Test-Path -LiteralPath (Join-Path $gatewayDir 'dist\index.js'))) {
  Write-Host 'Building gateway TypeScript bundle...' -ForegroundColor Cyan
  Push-Location -LiteralPath $gatewayDir
  try {
    & $npmCmd.Source install --no-audit --no-fund
    if ($LASTEXITCODE -ne 0) { throw "npm install (dev) failed with exit code $LASTEXITCODE" }
    & $npmCmd.Source run build
    if ($LASTEXITCODE -ne 0) { throw "npm run build failed with exit code $LASTEXITCODE" }
  } finally {
    Pop-Location
  }
}

Write-Host ''
Write-Host 'FloatNeko v0.9.2 installed successfully! Next steps:' -ForegroundColor Green
Write-Host '1. Restart or reload Antigravity IDE and enable "FloatNeko" in Plugins.'
Write-Host '2. Open the "FloatNeko" side pane and click "Start Gateway".'
Write-Host '3. Turn on Tailscale on PC and Android (or enable LAN Access in the side pane), install floatneko-v0.9.2.apk, and scan the pairing QR code.'
Write-Host '   (If the phone cannot connect over Tailscale, allow inbound TCP port 8787 for Tailscale in Windows Firewall.)' -ForegroundColor DarkGray
