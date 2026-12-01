#Requires -RunAsAdministrator
[CmdletBinding()]
param(
    [string]$CloudflaredPath = '',
    [string]$CloudflaredConfig = '',
    [string]$TunnelId = '',
    [string]$TaskName = 'HomYai Karaoke Tunnel'
)

$ErrorActionPreference = 'Stop'
if (-not $CloudflaredConfig) { $CloudflaredConfig = Join-Path $env:USERPROFILE '.cloudflared\config.yml' }
if (-not $CloudflaredPath) {
    foreach ($candidate in @('C:\Program Files (x86)\cloudflared\cloudflared.exe', 'C:\Program Files\cloudflared\cloudflared.exe')) {
        if (Test-Path $candidate) { $CloudflaredPath = $candidate; break }
    }
}
if (-not $CloudflaredPath -or -not (Test-Path $CloudflaredPath)) { throw 'cloudflared.exe not found. Pass -CloudflaredPath.' }
$CloudflaredConfig = (Resolve-Path $CloudflaredConfig -ErrorAction Stop).Path
$configText = Get-Content -Raw -LiteralPath $CloudflaredConfig
if (-not $TunnelId) { $TunnelId = ([regex]::Match($configText, '(?m)^\s*tunnel:\s*(\S+)')).Groups[1].Value }
if (-not $TunnelId) { throw "No tunnel ID found in $CloudflaredConfig" }

Write-Host "Config: $CloudflaredConfig"
Write-Host "Tunnel: $TunnelId"
Write-Host 'Stopping duplicate Karaoke cloudflared processes only...'
$stopped = @()
Get-CimInstance Win32_Process -Filter "Name='cloudflared.exe'" -ErrorAction SilentlyContinue |
    Where-Object { $_.CommandLine -and ($_.CommandLine -like "*$TunnelId*" -or $_.CommandLine -like '*cloudflared-quick.yml*') } |
    ForEach-Object {
        Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
        $stopped += $_.ProcessId
    }
if ($stopped.Count) { Write-Host "Stopped PID: $($stopped -join ', ')" } else { Write-Host 'No duplicate process found.' }
Start-Sleep -Seconds 2

$arguments = "--config `"$CloudflaredConfig`" tunnel --no-autoupdate run $TunnelId"
$action = New-ScheduledTaskAction -Execute $CloudflaredPath -Argument $arguments
$trigger = New-ScheduledTaskTrigger -AtStartup
$principal = New-ScheduledTaskPrincipal -UserId 'SYSTEM' -LogonType ServiceAccount -RunLevel Highest
$settings = New-ScheduledTaskSettingsSet -Hidden -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries `
    -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1) -ExecutionTimeLimit ([TimeSpan]::Zero)

Register-ScheduledTask -TaskName $TaskName -Action $action -Trigger $trigger -Principal $principal `
    -Settings $settings -Description 'Cloudflare Named Tunnel for HOMYAI Karaoke' -Force | Out-Null
Start-ScheduledTask -TaskName $TaskName
Start-Sleep -Seconds 6

Get-ScheduledTask -TaskName $TaskName | Select-Object TaskName, State
Get-CimInstance Win32_Process -Filter "Name='cloudflared.exe'" |
    Where-Object { $_.CommandLine -and $_.CommandLine -like "*$TunnelId*" } |
    Select-Object ProcessId, ParentProcessId, CommandLine

& $CloudflaredPath tunnel info $TunnelId 2>&1 | Select-Object -First 20
