param([switch]$WithEureka, [switch]$SkipBuild, [ValidateRange(0,30000)][int]$PortOffset=0)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$modules = @('farm-plot-service','agro-environment-service','crop-suitability-service','water-demand-service','water-budget-service','irrigation-journal-service')
$ports = @(8081,8082,8083,8084,8085,8086) | ForEach-Object { $_ + $PortOffset }
$registryPort = 8761 + $PortOffset
if ($WithEureka) { $ports += $registryPort }
foreach ($port in $ports) {
    if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) {
        throw "Port $port is already in use. Stop its existing application first. No existing process was stopped."
    }
}
if (-not $SkipBuild) {
    & "$PSScriptRoot/mvnw.cmd" -B clean -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw 'Build failed. No service was started.' }
}
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { (Get-Command java.exe).Source }
$state = Join-Path $PSScriptRoot '.demo'
New-Item -ItemType Directory -Path $state -Force | Out-Null
$started = @()
function Start-DemoJar($name, $relativeJar, $arguments) {
    $jar = Join-Path $PSScriptRoot $relativeJar
    if (-not (Test-Path -LiteralPath $jar)) { throw "Missing $jar. Run without -SkipBuild first." }
    $proc = Start-Process -FilePath $java -ArgumentList (@('-Xmx192m','-jar',('"' + $jar + '"')) + $arguments) -WorkingDirectory $PSScriptRoot -WindowStyle Hidden -RedirectStandardOutput (Join-Path $state "$name.log") -RedirectStandardError (Join-Path $state "$name.err") -PassThru
    $script:started += [pscustomobject]@{ Name=$name; Pid=$proc.Id; Jar=$jar }
    ConvertTo-Json -InputObject @($script:started) | Set-Content -LiteralPath (Join-Path $state 'processes.json')
}
try {
    if ($WithEureka) { Start-DemoJar 'eureka-server' 'Infrastructure/eureka-server/target/eureka-server-0.1.0-SNAPSHOT.jar' @("--server.port=$registryPort") }
    $discovery = if ($WithEureka) { 'true' } else { 'false' }
    for ($i=0; $i -lt $modules.Count; $i++) {
        $module = $modules[$i]
        Start-DemoJar $module "Backend/$module/target/$module-0.1.0-SNAPSHOT.jar" @('--spring.profiles.active=hello-demo',"--server.port=$(8081+$PortOffset+$i)","--eureka.client.enabled=$discovery","--eureka.client.serviceUrl.defaultZone=http://localhost:$registryPort/eureka/")
    }
    for ($i=0; $i -lt 6; $i++) {
        $url = "http://localhost:$(8081+$PortOffset+$i)/hello"
        $ready = $false
        for ($attempt=0; $attempt -lt 90; $attempt++) {
            try {
                $reply = Invoke-WebRequest -Uri $url -TimeoutSec 2 -UseBasicParsing
                if ($reply.Content -eq "Hello from MS$($i+1)") { $ready=$true; break }
            } catch { Start-Sleep -Milliseconds 500 }
        }
        if (-not $ready) { throw "$url did not start. See .demo logs. Run Stop-HelloDemo.ps1 to stop this attempt." }
        Write-Host "$url  $($reply.Content)"
    }
    if ($WithEureka) { Write-Host "Eureka: http://localhost:$registryPort (allow registration time)" }
    Write-Host 'Demo remains running. Stop it with: .\Stop-HelloDemo.ps1'
} catch {
    Write-Error $_
    exit 1
}
