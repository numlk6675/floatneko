param(
  [switch]$OpenPanel
)

$ErrorActionPreference = 'Stop'
$pluginRoot = Split-Path -Parent $PSScriptRoot
$gatewayDir = Join-Path $pluginRoot 'gateway'
$distEntry = Join-Path $gatewayDir 'dist\index.js'
$dataDir = Join-Path $env:USERPROFILE '.gemini\config\floatneko'
$configPath = Join-Path $dataDir 'config.json'
$logPath = Join-Path $dataDir 'gateway.log'
$port = 8787

if (Test-Path -LiteralPath $configPath) {
  try {
    $cfg = Get-Content -LiteralPath $configPath -Raw -Encoding UTF8 -ErrorAction Stop | ConvertFrom-Json
    if ($null -ne $cfg.port) {
      if ($cfg.port -is [bool] -or $cfg.port -is [string] -and $cfg.port -notmatch '^\d+$') {
        Write-Warning "Invalid port in ${configPath}; falling back to port $port."
      } else {
        $parsedPort = [int64]$cfg.port
        if ($parsedPort -ge 1 -and $parsedPort -le 65535 -and $parsedPort -eq $cfg.port) {
          $port = [int]$parsedPort
        } else {
          Write-Warning "Port out of range (1-65535) in ${configPath}; falling back to port $port."
        }
      }
    }
  } catch {
    Write-Warning "Invalid FloatNeko config.json at ${configPath}; falling back to port $port."
  }
}

$healthUrl = "http://127.0.0.1:$port/api/health"
$panelUrl = "http://127.0.0.1:$port/desktop"

function Test-GatewayAlive {
  try {
    # Bypass system HTTP_PROXY / WinINET proxy explicitly when probing loopback
    $req = [System.Net.HttpWebRequest]::Create($healthUrl)
    $req.Method = 'GET'
    $req.Timeout = 2000
    $req.ReadWriteTimeout = 2000
    $req.Proxy = $null
    $resp = $req.GetResponse()
    try {
      $reader = New-Object System.IO.StreamReader($resp.GetResponseStream(), [System.Text.Encoding]::UTF8)
      $body = $reader.ReadToEnd()
      $reader.Dispose()
    } finally {
      $resp.Dispose()
    }
    $parsed = $body | ConvertFrom-Json
    return ($parsed.ok -eq $true -and ($parsed.service -eq 'floatneko' -or $null -ne $parsed.botName))
  } catch {
    return $false
  }
}

function Resolve-NodeExe {
  if ($env:FLOATNEKO_NODE_EXE -and (Test-Path -LiteralPath $env:FLOATNEKO_NODE_EXE)) {
    $leaf = Split-Path -Leaf $env:FLOATNEKO_NODE_EXE
    if ($leaf -match '^node(\.exe)?$') {
      return $env:FLOATNEKO_NODE_EXE
    }
  }
  $cmd = Get-Command node.exe -ErrorAction SilentlyContinue
  if (-not $cmd) { $cmd = Get-Command node -ErrorAction SilentlyContinue }
  if ($cmd -and $cmd.Source -and (Test-Path -LiteralPath $cmd.Source)) {
    return $cmd.Source
  }
  foreach ($candidate in @(
    'C:\Program Files\nodejs\node.exe',
    (Join-Path $env:LOCALAPPDATA 'Programs\nodejs\node.exe'),
    $(if ($env:NVM_SYMLINK) { Join-Path $env:NVM_SYMLINK 'node.exe' })
  )) {
    if ($candidate -and (Test-Path -LiteralPath $candidate)) { return $candidate }
  }
  throw 'Node.js 22.13+ executable not found in PATH.'
}

if (-not (Test-Path -LiteralPath $distEntry)) {
  throw "Gateway build output missing: $distEntry. Please run 'npm install && npm run build' inside plugin/gateway."
}

if (-not (Test-GatewayAlive)) {
  # Check if another unrelated process already holds the port
  $existing = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
  if ($existing) {
    $proc = Get-CimInstance Win32_Process -Filter "ProcessId=$($existing.OwningProcess)" -ErrorAction SilentlyContinue
    throw "Port $port is already occupied by another process (PID $($existing.OwningProcess): $($proc.Name)). Please change 'port' in $configPath or stop that process."
  }

  New-Item -ItemType Directory -Force -Path $dataDir | Out-Null
  $nodeExe = Resolve-NodeExe

  # Rotate oversized gateway log (>2 MB) before spawning
  if ((Test-Path -LiteralPath $logPath) -and (Get-Item -LiteralPath $logPath).Length -gt 2MB) {
    Clear-Content -LiteralPath $logPath -ErrorAction SilentlyContinue
  }

  $cmdLine = "cmd.exe /c `"`"$nodeExe`" `"$distEntry`" >> `"$logPath`" 2>&1`""
  $spawned = $false
  try {
    $startupInfo = New-CimInstance -ClassName Win32_ProcessStartup -Property @{ ShowWindow = [uint16]0 } -ClientOnly
    $res = Invoke-CimMethod -ClassName Win32_Process -MethodName Create -Arguments @{
      CommandLine = $cmdLine
      CurrentDirectory = $gatewayDir
      ProcessStartupInformation = $startupInfo
    }
    if ($res.ReturnValue -eq 0) { $spawned = $true }
  } catch {
    $spawned = $false
  }

  if (-not $spawned) {
    Start-Process -FilePath $nodeExe -ArgumentList "`"$distEntry`"" -WorkingDirectory $gatewayDir -WindowStyle Hidden -RedirectStandardError $logPath
  }

  $ready = $false
  for ($i = 0; $i -lt 32; $i++) {
    Start-Sleep -Milliseconds 250
    if (Test-GatewayAlive) { $ready = $true; break }
  }

  if (-not $ready) {
    $tail = ''
    if (Test-Path -LiteralPath $logPath) {
      $tail = (Get-Content -LiteralPath $logPath -Tail 8 -ErrorAction SilentlyContinue) -join ' | '
    }
    if ($tail) {
      throw "FloatNeko gateway failed to start on port ${port}: $tail"
    }
    throw "FloatNeko gateway failed to respond on port $port within timeout. Check Node.js >= 22.13 and $logPath."
  }
}

if ($OpenPanel) {
  Start-Process $panelUrl
}
