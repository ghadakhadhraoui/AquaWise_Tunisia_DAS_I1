# Verify the standard AquaWise deployment without changing its containers or data.
$ErrorActionPreference = 'Stop'
$compose = (Resolve-Path (Join-Path $PSScriptRoot '../Backend/docker-compose.yml')).Path
$services = @(docker compose -f $compose config --services)
if ($LASTEXITCODE -or !$services.Count) { throw 'Could not read the Compose file.' }
$ids = @(docker compose -f $compose ps --all --quiet)
if ($LASTEXITCODE -or !$ids.Count) { throw 'No AquaWise containers found.' }
$containers = docker inspect @ids | ConvertFrom-Json
if ($LASTEXITCODE) { throw 'Cannot inspect the AquaWise containers.' }

$issues = @()
foreach ($service in $services) {
    $matching = @($containers | Where-Object { $_.Config.Labels.'com.docker.compose.service' -eq $service })
    if ($matching.Count -ne 1) {
        $issues += "$service has $($matching.Count) containers, expected one"
        continue
    }
    $container = $matching[0]
    $files = $container.Config.Labels.'com.docker.compose.project.config_files'
    if ($files -ne $compose) { $issues += "$service uses a different Compose configuration ($files)" }
    if ($container.State.Health.Status -ne 'healthy') { $issues += "$service is not healthy" }
    if ($service -match '^(ms[1-6]|eureka|config|gateway)$') {
        if ($container.Mounts | Where-Object { $_.Destination -eq '/app.jar' }) {
            $issues += "$service uses a mounted JAR"
        }
        if ($container.Config.Image -ne "aquawise-cp2-$service") {
            $issues += "$service uses unexpected image $($container.Config.Image)"
        }
    }
    [pscustomobject]@{ Service=$service; Image=$container.Config.Image; Health=$container.State.Health.Status }
}
if ($issues.Count) { throw ($issues -join [Environment]::NewLine) }
Write-Host "Verified $($services.Count) healthy services using only $compose."
