[CmdletBinding()]
param(
    [string]$CloudflaredPath = '',
    [string]$Target = 'http://127.0.0.1:8787',
    [string]$RepoRoot = (Split-Path -Parent $PSScriptRoot),
    [switch]$StartServer,
    [string]$ServerRoot = '',
    [string]$NodePath = 'node'
)

$ErrorActionPreference = 'Stop'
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
    if (-not (Test-Path $serverScript)) {
        throw "-StartServer was specified, but server.mjs was not found at $serverScript. Pass the actual server directory with -ServerRoot."
    }
    Write-Host "Starting server: $serverScript"
    Start-Process -FilePath $NodePath -ArgumentList @('server.mjs') -WorkingDirectory $ServerRoot | Out-Null
    Start-Sleep -Seconds 2
}

$cloudflared = Find-Cloudflared
$targetUri = [Uri]$Target
if ($targetUri.Scheme -ne 'http' -or -not $targetUri.Host) { throw "Invalid -Target: $Target" }
Write-Host "Starting Quick Tunnel: $cloudflared tunnel --no-autoupdate --url $Target"
Write-Host 'Waiting for https://<name>.trycloudflare.com ... Press Ctrl+C to stop.'

$process = [Diagnostics.Process]::new()
$process.StartInfo = [Diagnostics.ProcessStartInfo]::new()
$process.StartInfo.FileName = $cloudflared
$process.StartInfo.WorkingDirectory = $repo
$process.StartInfo.Arguments = "tunnel --no-autoupdate --url `"$Target`""
$process.StartInfo.UseShellExecute = $false
$process.StartInfo.RedirectStandardOutput = $true
$process.StartInfo.RedirectStandardError = $true
$process.StartInfo.CreateNoWindow = $true
$process.EnableRaisingEvents = $true
$updated = $false

$handleLine = {
    param($line)
    if ([string]::IsNullOrWhiteSpace($line)) { return }
    Write-Host $line
    if (-not $script:updated) {
        $match = [regex]::Match($line, 'https://[a-z0-9-]+\.trycloudflare\.com', 'IgnoreCase')
        if ($match.Success) {
            $script:updated = $true
            try {
                & powershell.exe -NoProfile -ExecutionPolicy Bypass -File $updater -RepoRoot $repo -TunnelUrl $match.Value
                if ($LASTEXITCODE -ne 0) { Write-Warning "Config updater returned exit code $LASTEXITCODE." }
            } catch { Write-Error "Tunnel URL detected, but config update failed: $($_.Exception.Message)" }
        }
    }
}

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
