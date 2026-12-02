$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'MS4Demo.Common.ps1')
$lock = Lock-MS4Demo
try {
    $records = @(Read-MS4DemoProcesses)
    if ($records.Count -gt 0) {
        Stop-OwnedDemoProcesses $records
    } else {
        Write-Host 'No demo processes are recorded for this worktree.'
    }
} finally {
    $lock.Dispose()
}
