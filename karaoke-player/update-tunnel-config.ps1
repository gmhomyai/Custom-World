[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string]$TunnelUrl,

    [string]$RepoRoot = '',
    [switch]$DryRun,
    [switch]$NoPush
)

$ErrorActionPreference = 'Stop'

if (-not $RepoRoot) { $RepoRoot = Split-Path -Parent $PSScriptRoot }

function Log([string]$Message) {
    Write-Host "[$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')] $Message"
}

$repo = (Resolve-Path $RepoRoot).Path
$configPath = Join-Path $repo 'karaoke-player\server-config.json'
$normalized = $TunnelUrl.Trim().TrimEnd('/')

try {
    $uri = [Uri]$normalized
    if ($uri.Scheme -ne 'https' -or
        $uri.Host -notmatch '^[a-z0-9][a-z0-9.-]*[a-z0-9]$' -or
        $uri.AbsolutePath -ne '/') {
        throw 'TunnelUrl must be an HTTPS hostname without a path, for example https://qd.je.'
    }
} catch {
    throw "Invalid tunnel URL: $($_.Exception.Message)"
}

if (-not (Test-Path $configPath)) { throw "Config file not found: $configPath" }
$config = Get-Content -Raw -LiteralPath $configPath | ConvertFrom-Json
$newOnlineUrl = "$normalized/karaoke-player/"
$oldOnlineUrl = [string]$config.onlineUrl
$config.onlineUrl = $newOnlineUrl
$json = $config | ConvertTo-Json -Depth 10

if ($oldOnlineUrl -eq $newOnlineUrl) {
    Log "No change: onlineUrl is already $newOnlineUrl"
    exit 0
}

Log "onlineUrl: '$oldOnlineUrl' -> '$newOnlineUrl'"
if ($DryRun) {
    Log 'Dry-run: no file, commit, or push was performed.'
    exit 0
}

[IO.File]::WriteAllText($configPath, "$json`r`n", [Text.UTF8Encoding]::new($false))
Log "Updated $configPath"

function Git([string[]]$Arguments) {
    & git.exe -C $repo @Arguments
    if ($LASTEXITCODE -ne 0) { throw "git $($Arguments -join ' ') failed with exit code $LASTEXITCODE" }
}

Git @('add', '--', 'karaoke-player/server-config.json')
Git @('commit', '-m', 'Update online tunnel URL', '--', 'karaoke-player/server-config.json')

if ($NoPush) {
    Log 'NoPush: commit created locally; push was skipped.'
    exit 0
}

try {
    Git @('push', 'origin', 'main')
    Log 'Pushed server-config.json to origin/main.'
} catch {
    Write-Error "Config was updated and committed locally, but push failed. Check git credentials/permissions and retry: $($_.Exception.Message)"
    exit 2
}
