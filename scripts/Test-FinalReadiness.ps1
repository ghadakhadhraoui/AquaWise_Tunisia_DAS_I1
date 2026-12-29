#Requires -Version 7.0
# Read-only checks for the two local classroom deployments.
param([ValidateSet('aquawise-cp2','aquawise-validation')] [string] $Project='aquawise-cp2')
$ErrorActionPreference='Stop'
Set-Location (Join-Path $PSScriptRoot '..')
$compose='Backend/docker-compose.yml'
$ids=@(docker compose -p $Project -f $compose ps --quiet)
if($ids.Count -ne 14){throw 'Start the requested Docker project first.'}
$containers=docker inspect @ids|ConvertFrom-Json
foreach($container in $containers){
    if($container.State.Health.Status -ne 'healthy'){throw "$($container.Name) is not healthy"}
}
$gateway=$containers|Where-Object {$_.Config.Labels.'com.docker.compose.service' -eq 'gateway'}
if($gateway.NetworkSettings.Ports.'8080/tcp'[0].HostPort -ne '18080'){throw 'Unexpected gateway port'}
$ErrorActionPreference='Stop'
$u=(Get-Content Documentation/aquawise-realm.json -Raw|ConvertFrom-Json).users|Where-Object username -eq farmer
$a=Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8180/realms/aquawise/protocol/openid-connect/token' -Body @{client_id='aquawise-postman';grant_type='password';username=$u.username;password=$u.credentials[0].value}
$h=@{Authorization="Bearer $($a.access_token)"}
$base='http://127.0.0.1:18080'

$apps=(Invoke-RestMethod "$base/eureka/apps" -Headers $h).applications.application
foreach($id in 1..6){
    $svc="ms$id"
    $name="$Project-$svc-1"
    $log=docker logs $name 2>&1 | Select-String -SimpleMatch "Located environment: name=$svc-" | Where-Object { $_.Line.Contains('profiles=[docker]') } | Select-Object -Last 1
    if(!$log){throw "$svc missing Docker profile confirmation in current logs"}
    $app=$apps|Where-Object name -like "$svc-*"
    if('UP' -notin $app.instance.status){throw "$svc is not UP in Eureka"}
    $doc=Invoke-RestMethod "$base/$svc/v3/api-docs" -Headers $h
    $paths=$doc.paths.PSObject.Properties
    $file=Get-ChildItem "Documentation/References/0${id}_*Handbook.md"
    $checked=0
    foreach($line in (Select-String -Path $file -Pattern '^\| `(GET|POST|PUT|DELETE|PATCH) /api/')){
        $verb,$route=$line.Line.Split('|')[1].Trim().Trim([char]96).Split(' ')
        $route=$route.Split('?')[0] -replace '\{[^}]+\}','{}'
        if(!($paths|Where-Object {($_.Name -replace '\{[^}]+\}','{}') -eq $route -and $_.Value.$verb})){throw "$svc missing $verb $route in OpenAPI"}
        $checked++
    }
    if(!$checked){throw "No public contracts identified for $svc"}
    $hello=Invoke-WebRequest "$base/$svc/hello" -Headers $h
    "$($app.name) | Config Server docker | Eureka UP | hello $($hello.StatusCode) | $checked handbook endpoints in Swagger"
}
$leaf=Invoke-RestMethod "$base/leaf/health" -Headers $h
if(!$leaf.modelLoaded -or $leaf.fieldValidated){throw 'Check the lab deployment and field gate'}
"Leaf model loaded | field classification disabled"
docker exec "$Project-mysql-1" sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -N -e "select distinct user, db from information_schema.processlist where db like 0x255f6462 order by db"'
if($LASTEXITCODE){throw 'Could not list database connections'}
docker exec "$Project-rabbitmq-1" rabbitmqctl -q list_queues name consumers messages_ready messages_unacknowledged
if($LASTEXITCODE){throw 'Could not read RabbitMQ queue state'}
