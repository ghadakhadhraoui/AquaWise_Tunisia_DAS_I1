$ErrorActionPreference = 'Stop'
$state = Join-Path $PSScriptRoot '.demo/processes.json'
if (-not (Test-Path -LiteralPath $state)) { Write-Host 'No recorded demo processes.'; exit 0 }
$entries = Get-Content -LiteralPath $state -Raw | ConvertFrom-Json
foreach ($entry in $entries) {
    $proc = Get-CimInstance Win32_Process -Filter "ProcessId = $($entry.Pid)" -ErrorAction SilentlyContinue
    if ($proc -and $proc.CommandLine -and $proc.CommandLine.Contains($entry.Jar)) {
        Stop-Process -Id $entry.Pid
        Write-Host "Stopped $($entry.Name)"
    }
}
