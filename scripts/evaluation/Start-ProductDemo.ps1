[CmdletBinding()]
param (
    [switch]$Prepare,
    [string]$Jdk25
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'MS4Demo.Common.ps1')
Set-DemoState ProductDemo

$registryPort = 8761
$gatewayPort = 8080
$frontendPort = 4201
$services = @(
    [pscustomobject]@{ Name = 'MS1-FARM-PLOT'; Module = 'farm-plot-service'; Port = 8081 }
    [pscustomobject]@{ Name = 'MS2-AGRO-ENVIRONMENT'; Module = 'agro-environment-service'; Port = 8082 }
    [pscustomobject]@{ Name = 'MS3-CROP-SUITABILITY'; Module = 'crop-suitability-service'; Port = 8083 }
    [pscustomobject]@{ Name = 'MS4-WATER-DEMAND'; Module = 'water-demand-service'; Port = 8084 }
    [pscustomobject]@{ Name = 'MS5-WATER-BUDGET'; Module = 'water-budget-service'; Port = 8085 }
    [pscustomobject]@{ Name = 'MS6-IRRIGATION-JOURNAL'; Module = 'irrigation-journal-service'; Port = 8086 }
)
$registry = "http://127.0.0.1:$registryPort"
$gateway = "http://127.0.0.1:$gatewayPort"
$frontendUrl = "http://127.0.0.1:$frontendPort"
$preview = '/api/v1/water-estimates/preview?et0=6&kc=1.15&areaM2=5000&efficiency=0.9'
$records = @()

function Assert-ProductPortsFree {
    $occupied = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners().Port
    $ports = @($registryPort, $gatewayPort, $frontendPort) + $services.Port
    $busy = @($ports | Where-Object { $_ -in $occupied })
    if ($busy.Count) { throw "Product demo ports already in use: $($busy -join ', ')." }
}

function Start-ProductProcess($name, $executable, $arguments, $directory) {
    $process = Start-Process -FilePath $executable -ArgumentList $arguments -WorkingDirectory $directory `
        -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $logDir "$name.log") `
        -RedirectStandardError (Join-Path $logDir "$name.err.log")
    $script:records += [pscustomobject]@{
        Name = $name
        ProcessId = $process.Id
        Executable = $executable
        StartTicks = [string]$process.StartTime.ToUniversalTime().Ticks
    }
    Save-MS4DemoProcesses $script:records
    Write-Host "Started $name (PID $($process.Id))."
}

function Wait-ProductReady($name, [scriptblock]$check, [int]$seconds = 90) {
    $record = $script:records | Where-Object Name -eq $name
    $deadline = [DateTime]::UtcNow.AddSeconds($seconds)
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

function Get-ProductHttp($url, $accept = 'application/json') {
    Invoke-WebRequest -Uri $url -UseBasicParsing -Headers @{ Accept = $accept } -TimeoutSec 4
}

function Test-ProductRegistration($applications, [string]$name, [int]$port) {
    $application = $applications | Where-Object name -eq $name
    [bool]($application.instance | Where-Object { $_.status -eq 'UP' -and $_.port.'$' -eq $port })
}

function Test-ProductPreview($url) {
    $result = (Get-ProductHttp "$url$preview").Content | ConvertFrom-Json
    [Math]::Abs($result.etcMm - 6.9) -lt 0.0001 -and
        [Math]::Abs($result.cropUseM3 - 34.5) -lt 0.0001 -and
        [Math]::Abs($result.grossM3 - (34.5 / 0.9)) -lt 0.0001
}

$lock = Lock-MS4Demo
try {
    foreach ($record in @(Read-MS4DemoProcesses)) {
        if (Find-OwnedDemoProcess $record) {
            throw 'A product demo is already running from this worktree. Use Stop-ProductDemo.ps1 to stop it.'
        }
    }
    Assert-ProductPortsFree

    $jdk = Resolve-Jdk25 $Jdk25
    $java = Join-Path $jdk 'bin/java.exe'
    $node = (Get-Command node.exe -ErrorAction Stop).Source
    $frontend = Join-Path $script:DemoRoot 'Frontend'
    $cli = Join-Path $frontend 'node_modules/@angular/cli/bin/ng.js'
    if ($Prepare) {
        Build-MS4DemoJava $jdk -AllServices
        $npm = (Get-Command npm.cmd -ErrorAction Stop).Source
        Push-Location $frontend
        try {
            & $npm ci --no-audit --no-fund
            if ($LASTEXITCODE) { throw "Angular dependency setup failed (exit $LASTEXITCODE)." }
            & $npm run build
            if ($LASTEXITCODE) { throw "Angular build failed (exit $LASTEXITCODE)." }
        } finally { Pop-Location }
    }
    if (!(Test-Path -LiteralPath $cli -PathType Leaf)) { throw 'Angular dependencies are missing. Run with -Prepare.' }

    $eurekaJar = 'Infrastructure/eureka-server/target/eureka-server-0.1.0-SNAPSHOT.jar'
    $gatewayJar = 'Infrastructure/api-gateway/target/api-gateway-0.0.1-SNAPSHOT.jar'
    foreach ($service in $services) {
        $module = $service.Module
        $service | Add-Member -NotePropertyName Jar -NotePropertyValue "Backend/$module/target/$module-0.1.0-SNAPSHOT.jar"
    }
    foreach ($jar in (@($eurekaJar, $gatewayJar) + $services.Jar)) {
        if (!(Test-Path -LiteralPath (Join-Path $script:DemoRoot $jar) -PathType Leaf)) {
            throw "Missing $jar. Run with -Prepare."
        }
    }

    Assert-ProductPortsFree
    $logDir = Join-Path $script:DemoStateDir ('run-' + [Guid]::NewGuid().ToString('N'))
    [void][IO.Directory]::CreateDirectory($logDir)
    Write-Host "Logs: $logDir"
    $flags = "--spring.profiles.active=default --server.address=127.0.0.1 --eureka.instance.ip-address=127.0.0.1 --eureka.client.serviceUrl.defaultZone=$registry/eureka/"

    Start-ProductProcess Eureka $java ('-jar "{0}" {1} --server.port={2}' -f $eurekaJar, $flags, $registryPort) $script:DemoRoot
    Wait-ProductReady Eureka { (Get-ProductHttp "$registry/" 'text/html').Content -match 'Eureka' }

    foreach ($service in $services) {
        $url = "http://127.0.0.1:$($service.Port)"
        Start-ProductProcess $service.Name $java ('-jar "{0}" {1} --server.port={2}' -f $service.Jar, $flags, $service.Port) $script:DemoRoot
        Wait-ProductReady $service.Name {
            $health = (Get-ProductHttp "$url/actuator/health").Content | ConvertFrom-Json
            $apps = (Get-ProductHttp "$registry/eureka/apps").Content | ConvertFrom-Json
            $health.status -eq 'UP' -and (Get-ProductHttp "$url/hello" 'text/plain').StatusCode -eq 200 -and
                (Test-ProductRegistration $apps.applications.application $service.Name $service.Port)
        }
    }

    Start-ProductProcess Gateway $java ('-jar "{0}" {1} --server.port={2}' -f $gatewayJar, $flags, $gatewayPort) $script:DemoRoot
    Wait-ProductReady Gateway {
        $apps = (Get-ProductHttp "$registry/eureka/apps").Content | ConvertFrom-Json
        (Test-ProductRegistration $apps.applications.application 'API-GATEWAY' $gatewayPort) -and
            (Test-ProductPreview $gateway)
    }

    Start-ProductProcess Angular $node ('"{0}" serve --host 127.0.0.1 --port {1}' -f $cli, $frontendPort) $frontend
    Wait-ProductReady Angular {
        $overview = (Get-ProductHttp "$frontendUrl/overview" 'text/html').Content
        $monitor = (Get-ProductHttp "$frontendUrl/technical/system-monitor" 'text/html').Content
        $apps = (Get-ProductHttp "$frontendUrl/api/eureka/apps").Content | ConvertFrom-Json
        $registered = @($services | Where-Object {
            Test-ProductRegistration $apps.applications.application $_.Name $_.Port
        })
        $overview -match '<app-root' -and $monitor -match '<app-root' -and
            $registered.Count -eq $services.Count -and (Test-ProductPreview $frontendUrl)
    } 120

    Write-Host "Overview: $frontendUrl/overview"
    Write-Host "System Monitor: $frontendUrl/technical/system-monitor"
    Write-Host "Eureka: $registry/"
    Write-Host "Preview via Gateway: $gateway$preview"
} catch {
    if ($records.Count -gt 0) { Stop-OwnedDemoProcesses $records }
    throw
} finally {
    $lock.Dispose()
}
