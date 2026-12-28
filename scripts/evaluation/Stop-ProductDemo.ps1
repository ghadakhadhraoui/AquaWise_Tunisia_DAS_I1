$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'MS4Demo.Common.ps1')
Set-DemoState ProductDemo

$lock = Lock-MS4Demo
try {
    $records = @(Read-MS4DemoProcesses)
    if ($records.Count -gt 0) {
        Stop-OwnedDemoProcesses $records
    } else {
        Write-Host 'No product demo processes are recorded for this worktree.'
    }
} finally {
    $lock.Dispose()
}
