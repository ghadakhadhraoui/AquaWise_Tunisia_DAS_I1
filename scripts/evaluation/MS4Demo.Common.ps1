$script:DemoRoot = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$pathHash = [Security.Cryptography.SHA256]::Create()
try {
    $rootBytes = [Text.Encoding]::UTF8.GetBytes($script:DemoRoot.ToUpperInvariant())
    $demoKey = [BitConverter]::ToString($pathHash.ComputeHash($rootBytes)).Replace('-', '').Substring(0, 16)
} finally {
    $pathHash.Dispose()
}
function Set-DemoState([string]$name) {
    $script:DemoStateDir = Join-Path $env:LOCALAPPDATA "AquaWise/$name/$demoKey"
    $script:DemoStateFile = Join-Path $script:DemoStateDir 'processes.json'
}

Set-DemoState MS4Demo

function Lock-MS4Demo {
    [void][IO.Directory]::CreateDirectory($script:DemoStateDir)
    try {
        [IO.File]::Open((Join-Path $script:DemoStateDir 'lock'), 'OpenOrCreate', 'ReadWrite', 'None')
    } catch [IO.IOException] {
        throw 'A start or stop command is already running for this demo.'
    }
}

function Read-MS4DemoProcesses {
    if (Test-Path -LiteralPath $script:DemoStateFile) {
        $saved = Get-Content -LiteralPath $script:DemoStateFile -Raw | ConvertFrom-Json
        foreach ($record in $saved) { $record }
    }
}

function Save-MS4DemoProcesses($records) {
    $json = ConvertTo-Json -InputObject @($records) -Depth 3
    [IO.File]::WriteAllText($script:DemoStateFile, $json)
}

function Find-OwnedDemoProcess($record) {
    $process = Get-Process -Id $record.ProcessId -ErrorAction SilentlyContinue
    if ($process -and -not $process.HasExited -and $process.Path -eq $record.Executable -and
            [string]$process.StartTime.ToUniversalTime().Ticks -eq [string]$record.StartTicks) {
        $process
    }
}

function Stop-OwnedDemoProcesses($records) {
    $pending = @()
    for ($i = $records.Count - 1; $i -ge 0; $i--) {
        $record = $records[$i]
        $process = Find-OwnedDemoProcess $record
        if ($process) {
            # Include Angular's child processes after validating the saved root process.
            & "$env:SystemRoot/System32/taskkill.exe" /PID $process.Id /T /F | Out-Null
            [void]$process.WaitForExit(5000)
            if (Find-OwnedDemoProcess $record) {
                Write-Warning "Could not stop $($record.Name), PID $($record.ProcessId)."
                $pending = @($record) + $pending
            } else {
                Write-Host "Stopped $($record.Name)."
            }
        }
    }
    Save-MS4DemoProcesses $pending
    if ($pending.Count -gt 0) { throw 'One or more demo processes are still running.' }
}

function Resolve-Jdk25([string]$requested) {
    if ($requested) {
        $candidates = @($requested)
    } elseif ($env:AQUAWISE_JDK25) {
        $candidates = @($env:AQUAWISE_JDK25)
    } else {
        $candidates = @($env:JAVA_HOME)
        $candidates += @(Get-ChildItem (Join-Path $env:USERPROFILE '.jdks') -Directory -ErrorAction SilentlyContinue |
            Select-Object -ExpandProperty FullName)
        $java = Get-Command java.exe -ErrorAction SilentlyContinue
        if ($java) { $candidates += Split-Path (Split-Path $java.Source) }
    }
    foreach ($candidate in $candidates) {
        if (!$candidate) { continue }
        $javac = Join-Path $candidate 'bin/javac.exe'
        if ((Test-Path -LiteralPath $javac -PathType Leaf) -and
                (Test-Path -LiteralPath (Join-Path $candidate 'bin/java.exe') -PathType Leaf) -and
                ((& $javac -version | Out-String).Trim() -match '^javac 25(?:[.\s-]|$)')) {
            return (Resolve-Path -LiteralPath $candidate).Path
        }
    }
    throw 'Set AQUAWISE_JDK25 to your JDK 25 installation directory, or pass -Jdk25.'
}

function Build-MS4DemoJava([string]$jdk, [switch]$testsOnly, [switch]$allServices) {
    $savedJava = $env:JAVA_HOME
    $savedMaven = $env:MAVEN_USER_HOME
    $cacheLink = Join-Path $script:DemoStateDir ('maven-cache-' + [Guid]::NewGuid().ToString('N'))
    $cacheDir = if ($savedMaven) { $savedMaven } else { Join-Path $env:USERPROFILE '.m2' }

    # Maven Wrapper 3.3.4 for Windows indexes the directory's junction target.
    # Supply a temporary junction to the regular Maven cache for this build.
    [void][IO.Directory]::CreateDirectory($cacheDir)
    $cacheDir = (Resolve-Path -LiteralPath $cacheDir).Path
    $cacheItem = Get-Item -LiteralPath $cacheDir
    $cacheTarget = $cacheDir
    if ($cacheItem.LinkType -eq 'Junction' -and $cacheItem.Target) { $cacheTarget = @($cacheItem.Target)[0] }
    $null = New-Item -ItemType Junction -Path $cacheLink -Target $cacheTarget
    Push-Location $script:DemoRoot
    try {
        $env:JAVA_HOME = $jdk
        $env:MAVEN_USER_HOME = $cacheLink
        if ($testsOnly) {
            & .\mvnw.cmd -B -ntp -pl Backend/water-demand-service verify
            if ($LASTEXITCODE) { throw "MS4 tests failed (exit $LASTEXITCODE)." }
            return
        }
        if ($allServices) {
            & .\mvnw.cmd -B -ntp verify
            if ($LASTEXITCODE) { throw "Eureka and baseline service build failed (exit $LASTEXITCODE)." }
        } else {
            & .\mvnw.cmd -B -ntp -pl 'Infrastructure/eureka-server,Backend/water-demand-service' verify
            if ($LASTEXITCODE) { throw "Eureka/MS4 build failed (exit $LASTEXITCODE)." }
        }
        & .\mvnw.cmd -B -ntp -f Infrastructure/api-gateway/pom.xml verify
        if ($LASTEXITCODE) { throw "Gateway build failed (exit $LASTEXITCODE)." }
    } finally {
        Pop-Location
        $env:JAVA_HOME = $savedJava
        $env:MAVEN_USER_HOME = $savedMaven
        [IO.Directory]::Delete($cacheLink)
    }
}
