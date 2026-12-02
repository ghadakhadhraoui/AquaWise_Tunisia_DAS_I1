[CmdletBinding(DefaultParameterSetName = 'Demo')]
param (
    [Parameter(ParameterSetName = 'Demo')][switch]$Prepare,
    [Parameter(Mandatory, ParameterSetName = 'Tests')][switch]$TestsOnly,
    [string]$Jdk25
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'MS4Demo.Common.ps1')
$lock = Lock-MS4Demo
$records = @()

function Check-DemoPorts {
    $occupied = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners().Port
    $busy = @(4200, 8080, 8084, 8761 | Where-Object { $occupied -contains $_ })
    if ($busy.Count) { throw "Demo ports already in use: $($busy -join ', ')." }
}

function Start-DemoProcess($name, $executable, $arguments, $directory) {
    $options = @{
        FilePath = $executable
        ArgumentList = $arguments
        WorkingDirectory = $directory
        PassThru = $true
        WindowStyle = 'Hidden'
        RedirectStandardOutput = Join-Path $logDir "$name.log"
        RedirectStandardError = Join-Path $logDir "$name.err.log"
    }
    $process = Start-Process @options
    $script:records += [pscustomobject]@{
        Name = $name
        ProcessId = $process.Id
        Executable = $executable
        StartTicks = [string]$process.StartTime.ToUniversalTime().Ticks
    }
    Save-MS4DemoProcesses $script:records
    Write-Host "Started $name (PID $($process.Id))."
}

function Wait-DemoReady($name, [scriptblock]$check, [int]$seconds = 90) {
    $deadline = [DateTime]::UtcNow.AddSeconds($seconds)
    $record = $script:records | Where-Object Name -eq $name
    do {
        if (!(Find-OwnedDemoProcess $record)) { throw "$name stopped during startup. Check $logDir." }
        try {
            if (& $check) {
                Write-Host "$name is ready."
                return
            }
        } catch {
            Write-Verbose $_.Exception.Message
        }
        Start-Sleep -Seconds 1
    } while ([DateTime]::UtcNow -lt $deadline)
    throw "$name failed its readiness check within $seconds seconds. Check $logDir."
}

function Get-DemoHttp($url, $accept = 'application/json') {
    Invoke-WebRequest -Uri $url -UseBasicParsing -Headers @{ Accept = $accept } -TimeoutSec 4
}

function Test-Registration($url, $name, [int]$port) {
    $apps = (Get-DemoHttp $url).Content | ConvertFrom-Json
    $app = $apps.applications.application | Where-Object name -eq $name
    if (!$app) { return $false }
    return [bool]($app.instance | Where-Object { $_.status -eq 'UP' -and $_.port.'$' -eq $port })
}

try {
    $previous = @(Read-MS4DemoProcesses)
    foreach ($record in $previous) {
        if (Find-OwnedDemoProcess $record) {
            throw 'A demo process is already running. Use Stop-MS4Demo.ps1 before starting another run.'
        }
    }

    $jdk = Resolve-Jdk25 $Jdk25
    if ($TestsOnly) {
        Build-MS4DemoJava $jdk -TestsOnly
        return
    }

    Check-DemoPorts
    $frontend = Join-Path $script:DemoRoot 'Frontend'
    $node = (Get-Command node.exe -ErrorAction Stop).Source
    $cli = Join-Path $frontend 'node_modules/@angular/cli/bin/ng.js'
    if ($Prepare) {
        Build-MS4DemoJava $jdk
        if (!(Test-Path -LiteralPath $cli -PathType Leaf)) {
            $npm = (Get-Command npm.cmd -ErrorAction Stop).Source
            Push-Location $frontend
            try {
                & $npm ci --no-audit --no-fund
                if ($LASTEXITCODE) { throw "Angular dependency setup failed (exit $LASTEXITCODE)." }
            } finally { Pop-Location }
        }
    }
    if (!(Test-Path -LiteralPath $cli -PathType Leaf)) {
        throw 'Angular dependencies are missing. Run with -Prepare.'
    }

    $jars = @{
        Eureka = 'Infrastructure/eureka-server/target/eureka-server-0.1.0-SNAPSHOT.jar'
        MS4 = 'Backend/water-demand-service/target/water-demand-service-0.1.0-SNAPSHOT.jar'
        Gateway = 'Infrastructure/api-gateway/target/api-gateway-0.0.1-SNAPSHOT.jar'
    }
    foreach ($name in @($jars.Keys)) {
        $jars[$name] = Join-Path $script:DemoRoot $jars[$name]
        if (!(Test-Path -LiteralPath $jars[$name] -PathType Leaf)) {
            throw "$name JAR is missing. Run with -Prepare."
        }
    }

    Check-DemoPorts
    $logDir = Join-Path $script:DemoStateDir ('run-' + [Guid]::NewGuid().ToString('N'))
    [void][IO.Directory]::CreateDirectory($logDir)
    Write-Host "Logs: $logDir"
    $java = Join-Path $jdk 'bin/java.exe'
    $registry = 'http://127.0.0.1:8761'
    $ms4 = 'http://127.0.0.1:8084'
    $gateway = 'http://127.0.0.1:8080'
    $angular = 'http://127.0.0.1:4200'
    $preview = '/api/v1/water-estimates/preview?et0=6&kc=1.15&areaM2=5000&efficiency=0.9'
    $flags = "--spring.profiles.active=default --server.address=127.0.0.1 --eureka.instance.ip-address=127.0.0.1 --eureka.client.serviceUrl.defaultZone=$registry/eureka/"

    Start-DemoProcess Eureka $java ('-jar "{0}" {1} --server.port=8761' -f $jars.Eureka, $flags) $script:DemoRoot
    Wait-DemoReady Eureka { (Get-DemoHttp "$registry/" 'text/html').Content -match 'Eureka' }

    Start-DemoProcess MS4 $java ('-jar "{0}" {1} --server.port=8084' -f $jars.MS4, $flags) $script:DemoRoot
    Wait-DemoReady MS4 {
        $health = (Get-DemoHttp "$ms4/actuator/health").Content | ConvertFrom-Json
        $health.status -eq 'UP' -and (Test-Registration "$registry/eureka/apps" 'MS4-WATER-DEMAND' 8084)
    }

    Start-DemoProcess Gateway $java ('-jar "{0}" {1} --server.port=8080' -f $jars.Gateway, $flags) $script:DemoRoot
    $direct = (Get-DemoHttp "$ms4$preview").Content
    Wait-DemoReady Gateway {
        (Test-Registration "$registry/eureka/apps" 'API-GATEWAY' 8080) -and
            (Get-DemoHttp "$gateway$preview").Content -ceq $direct
    }

    Start-DemoProcess Angular $node ('"{0}" serve --host 127.0.0.1 --port 4200' -f $cli) $frontend
    Wait-DemoReady Angular {
        $page = (Get-DemoHttp "$angular/" 'text/html').Content
        $health = (Get-DemoHttp "$angular/api/ms4/actuator/health").Content | ConvertFrom-Json
        $page -match '<app-root' -and $health.status -eq 'UP' -and
            (Test-Registration "$angular/api/eureka/apps" 'MS4-WATER-DEMAND' 8084)
    } 120

    Write-Host "Dashboard: $angular/"
    Write-Host "Eureka: $registry/"
    Write-Host "Swagger: $ms4/swagger-ui.html"
    Write-Host "Preview via Gateway: $gateway$preview"
} catch {
    if ($records.Count -gt 0) { Stop-OwnedDemoProcesses $records }
    throw
} finally {
    $lock.Dispose()
}
