#Requires -RunAsAdministrator
[CmdletBinding()]
param(
    [string]$TaskName = 'HomYai HomyaiParty Tunnel',
    [string]$OldTaskName = 'HomYai Karaoke Tunnel'
)

$ErrorActionPreference = 'Stop'
$cloudflared = 'C:\Program Files (x86)\cloudflared\cloudflared.exe'
$config = 'C:\Users\homyai-home\.cloudflared\config-homyai.yml'
$tunnelId = 'a3829447-c24d-4f86-b0d8-cecb62aee927'
$oldTunnelId = 'ca0774a9-d0cc-494f-9e32-0380a4cc7e54'

if (-not (Test-Path $cloudflared)) { throw "cloudflared not found: $cloudflared" }
if (-not (Test-Path $config)) { throw "config not found: $config" }

Write-Host 'Stopping old Karaoke tunnel task...'
if (Get-ScheduledTask -TaskName $OldTaskName -ErrorAction SilentlyContinue) {
    Stop-ScheduledTask -TaskName $OldTaskName -ErrorAction SilentlyContinue
}
Start-Sleep -Seconds 2

Write-Host 'Killing any process still running the OLD tunnel...'
Get-CimInstance Win32_Process -Filter "Name='cloudflared.exe'" -ErrorAction SilentlyContinue |
    Where-Object { $_.CommandLine -and $_.CommandLine -like "*$oldTunnelId*" } |
    ForEach-Object {
        Write-Host "  stop PID $($_.ProcessId)"
        Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
    }
Start-Sleep -Seconds 2

Write-Host "Registering scheduled task '$TaskName'..."
$action = New-ScheduledTaskAction -Execute $cloudflared -Argument "--config `"$config`" tunnel --no-autoupdate run $tunnelId"
$trigger = New-ScheduledTaskTrigger -AtStartup
$principal = New-ScheduledTaskPrincipal -UserId 'SYSTEM' -LogonType ServiceAccount -RunLevel Highest
$settings = New-ScheduledTaskSettingsSet -Hidden -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries `
    -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1) -ExecutionTimeLimit ([TimeSpan]::Zero)

Register-ScheduledTask -TaskName $TaskName -Action $action -Trigger $trigger -Principal $principal `
    -Settings $settings -Description 'Cloudflare Named Tunnel for homyai.party (PalPanel + Karaoke)' -Force | Out-Null

Start-ScheduledTask -TaskName $TaskName
Start-Sleep -Seconds 8

Write-Host 'Removing old Karaoke tunnel task...'
Unregister-ScheduledTask -TaskName $OldTaskName -Confirm:$false -ErrorAction SilentlyContinue

Write-Host '=== task status ==='
Get-ScheduledTask -TaskName $TaskName | Select-Object TaskName, State | Format-List
Write-Host '=== process ==='
Get-CimInstance Win32_Process -Filter "Name='cloudflared.exe'" |
    Where-Object { $_.CommandLine -and $_.CommandLine -like "*$tunnelId*" } |
    Select-Object ProcessId, ParentProcessId, CommandLine | Format-List
Write-Host '=== tunnel connectors ==='
& $cloudflared --origincert 'C:\Users\homyai-home\.cloudflared\cert.pem' tunnel info $tunnelId 2>&1 | Select-Object -First 12
