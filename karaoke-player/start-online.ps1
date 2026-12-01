[CmdletBinding()]
param(
    [string]$CloudflaredPath = '',
    [string]$CloudflaredConfig = '',
    [string]$Target = 'http://127.0.0.1:8787',
    [string]$RepoRoot = '',
    [switch]$StartServer,
    [string]$ServerRoot = '',
    [string]$NodePath = 'node',
    [switch]$ForceRestart
)

$ErrorActionPreference = 'Stop'
if (-not $RepoRoot) { $RepoRoot = Split-Path -Parent $PSScriptRoot }
if (-not $CloudflaredConfig) { $CloudflaredConfig = Join-Path $env:USERPROFILE '.cloudflared\config.yml' }
$repo = (Resolve-Path $RepoRoot).Path
$updater = Join-Path $PSScriptRoot 'update-tunnel-config.ps1'

function Find-Cloudflared {
    if ($CloudflaredPath) { return $CloudflaredPath }
    $command = Get-Command cloudflared -ErrorAction SilentlyContinue
    if ($command) { return $command.Source }
    foreach ($candidate in @('C:\Program Files (x86)\cloudflared\cloudflared.exe', 'C:\Program Files\cloudflared\cloudflared.exe')) {
        if (Test-Path $candidate) { return $candidate }
    }
    throw 'cloudflared.exe not found. Install it or pass -CloudflaredPath.'
}

if ($StartServer) {
    if (-not $ServerRoot) { $ServerRoot = Join-Path $repo 'karaoke-player' }
    $serverScript = Join-Path $ServerRoot 'server.mjs'
    if (-not (Test-Path $serverScript)) { throw "server.mjs not found at $serverScript. Pass -ServerRoot." }
    $listening = Get-NetTCPConnection -State Listen -LocalPort 8787 -ErrorAction SilentlyContinue
    if ($listening) {
        Write-Host 'Server already listening on port 8787; not starting another.'
    } else {
        Write-Host "Starting server: $serverScript"
        Start-Process -FilePath $NodePath -ArgumentList @('server.mjs') -WorkingDirectory $ServerRoot | Out-Null
        Start-Sleep -Seconds 2
    }
}

$cloudflared = Find-Cloudflared
$tunnelConfig = (Resolve-Path $CloudflaredConfig -ErrorAction Stop).Path
$tunnelText = Get-Content -Raw -LiteralPath $tunnelConfig
$tunnelId = ([regex]::Match($tunnelText, '(?m)^\s*tunnel:\s*(\S+)')).Groups[1].Value
$hostname = ([regex]::Match($tunnelText, '(?m)^\s*-?\s*hostname:\s*(\S+)')).Groups[1].Value.TrimEnd('.')
if (-not $tunnelId) { throw "No tunnel ID found in $tunnelConfig" }
if (-not $hostname) { throw "No hostname found in $tunnelConfig; named tunnel ingress is required." }

$targetUri = [Uri]$Target
if ($targetUri.Scheme -ne 'http' -or -not $targetUri.Host) { throw "Invalid -Target: $Target" }

if (-not $ForceRestart) {
    $existing = Get-CimInstance Win32_Process -Filter "Name='cloudflared.exe'" -ErrorAction SilentlyContinue |
        Where-Object { $_.CommandLine -and $_.CommandLine -like "*$tunnelId*" } |
        Select-Object -First 1
    if ($existing) {
        Write-Host "Named tunnel already running (PID $($existing.ProcessId)); not starting another."
        exit 0
    }
    $info = & $cloudflared tunnel info $tunnelId 2>&1 | Out-String
    if ($info -match 'CONNECTOR ID' -and $info -match 'windows_amd64') {
        Write-Host 'Named tunnel already has active connectors; not starting another.'
        exit 0
    }
}

$publicUrl = "https://$hostname"
Write-Host "Using existing named tunnel '$tunnelId' ($publicUrl)"
& powershell.exe -NoProfile -ExecutionPolicy Bypass -File $updater -RepoRoot $repo -TunnelUrl $publicUrl
if ($LASTEXITCODE -ne 0) { Write-Warning "Config update returned exit code $LASTEXITCODE. Tunnel will still start." }

$process = [Diagnostics.Process]::new()
$process.StartInfo = [Diagnostics.ProcessStartInfo]::new()
$process.StartInfo.FileName = $cloudflared
$process.StartInfo.WorkingDirectory = $repo
$process.StartInfo.Arguments = "--config `"$tunnelConfig`" tunnel --no-autoupdate run `"$tunnelId`""
$process.StartInfo.UseShellExecute = $false
$process.StartInfo.RedirectStandardOutput = $true
$process.StartInfo.RedirectStandardError = $true
$process.StartInfo.CreateNoWindow = $true
$handleLine = { param($line) if (-not [string]::IsNullOrWhiteSpace($line)) { Write-Host $line } }
$process.add_OutputDataReceived({ param($sender, $event) & $handleLine $event.Data })
$process.add_ErrorDataReceived({ param($sender, $event) & $handleLine $event.Data })
try {
    [void]$process.Start()
    $process.BeginOutputReadLine()
    $process.BeginErrorReadLine()
    $process.WaitForExit()
    if ($process.ExitCode -ne 0) { throw "cloudflared exited with code $($process.ExitCode)." }
} finally {
    if (-not $process.HasExited) { $process.Kill() }
    $process.Dispose()
}
