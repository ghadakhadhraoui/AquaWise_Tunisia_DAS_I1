#Requires -Version 7.0
# Writes test records only in the disposable aquawise-validation project.
$ErrorActionPreference='Stop'
Set-Location (Join-Path $PSScriptRoot '..')
$project='aquawise-validation'
function Assert-Isolated {
    $ids=@(docker compose -p $project -f Backend/docker-compose.yml ps -q)
    if ($ids.Count -ne 14) {throw 'Expected all 14 disposable services'}
    $stack=docker inspect @ids | ConvertFrom-Json
    foreach($service in $stack){
        if($service.Config.Labels.'com.docker.compose.project' -ne $project){throw 'Unexpected project'}
        if($service.State.Health.Status -ne 'healthy'){throw "$($service.Name) not ready"}
        foreach($mount in $service.Mounts){
            if($mount.Type -eq 'volume' -and !$mount.Name.StartsWith($project+'_')){throw 'Not a disposable volume'}
        }
    }
    $bindings=foreach($container in $stack){
        foreach($property in $container.NetworkSettings.Ports.PSObject.Properties) {
            foreach($binding in $property.Value){if($binding.HostIp -eq '127.0.0.1'){$binding.HostPort}}
        }
    }
    foreach($port in '8180','18080','15672','4200'){
        if($port -notin $bindings){throw "Port $port is not owned by $project"}
    }
}
Assert-Isolated
$ErrorActionPreference='Stop'
$u=(Get-Content Documentation/aquawise-realm.json -Raw|ConvertFrom-Json).users|Where-Object username -eq farmer
$a=Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8180/realms/aquawise/protocol/openid-connect/token' -Body @{client_id='aquawise-postman';grant_type='password';username=$u.username;password=$u.credentials[0].value}
$h=@{Authorization="Bearer $($a.access_token)"}
$base='http://127.0.0.1:18080'

function Log-Line($msg){$line="$(Get-Date -Format HH:mm:ss)   $msg";Write-Host $line}
function Call-Service($ms,$path,$body=$null,$method='GET'){
 $opt=@{Headers=$h;TimeoutSec=55;SkipHttpErrorCheck=$true}
 if($null -ne $body){if($method -eq 'GET'){$method='POST'};$opt.Body=$body|ConvertTo-Json -Compress;$opt.ContentType='application/json'}
 $r=Invoke-WebRequest "$base/ms$ms/api/v1/$path" @opt -Method $method
 Log-Line "$($r.StatusCode)   $method   MS$ms /$($path.Split('?')[0])"
 if($r.StatusCode -ge 300){
    if($r.Content -is [byte[]]){throw [Text.Encoding]::UTF8.GetString($r.Content)}
    throw $r.Content
 }
 if($r.Content){return ($r.Content|ConvertFrom-Json)}
}
$today=[TimeZoneInfo]::ConvertTimeBySystemTimeZoneId([DateTimeOffset]::UtcNow,'Africa/Tunis').ToString('yyyy-MM-dd')


$runName='Kairouan - Gateway test '+[guid]::NewGuid().ToString().Substring(0,6)
$f=(Call-Service 1 farms @{name=$runName;latitude=35.6781;longitude=10.0963;areaM2=5000}).id
Log-Line "Farm saved · 5,000 m² near Kairouan · test coordinates"
$p=(Call-Service 1 "farms/$f/plots" @{name='Tomato - Gateway test';areaM2=1000;efficiencyFraction=0.8;irrigationMethod='DRIP'}).id

Log-Line "Plot saved · 1,000 m² · drip irrigation at 80% efficiency"
$m="environment/farms/$p"
if(!(Call-Service 2 'environment/farms'|Where-Object id -eq $p)){throw 'Plot missing'}
Log-Line "MS2 → MS1 · the new plot appears in the monitoring list"
$w=Call-Service 2 "$m/weather"
Log-Line "MS2 · $($w.weatherSnapshot.provider) $($w.weatherSnapshot.temperatureC) °C · SoilGrids pH $($w.soilObservation.pH) · $($w.soilObservation.source)"
$week=Call-Service 2 "$m/forecast"
Log-Line "Forecast · $($week.days.Count) days · $($week.provider) · stale $($week.stale)"
$c=(Call-Service 3 crops|Where-Object code -eq TOMATO).id
$check=Call-Service 3 crop-assessments @{plotId=$p;cropId=$c;plantingDate=$today}
Log-Line "MS3 assessment · $($check.status) · $($check.reason)"
$t=(Call-Service 3 plantings @{plotId=$p;cropId=$c;plantedOn=$today}).publicId
$kc=(Call-Service 3 "crops/plots/$p/daily-kc").kc

Log-Line "MS3 · test planting saved · today's tomato Kc $kc"

if($week.days.Count -lt 7 -or $week.demoData -or $w.demoData){throw 'Live weather missing'}
$resp=Invoke-WebRequest "$base/ms1/api/v1/farms/$f/plots" -Headers $h -Method POST -Body '{"name":"Overflow","areaM2":4500}' -ContentType application/json -SkipHttpErrorCheck
if($resp.StatusCode -ne 409){throw 'Over-allocation accepted'}
Log-Line 'PASS MS1 · oversized plot rejected with 409'
$rule=@{name='Validation only';type='HIGH_TEMPERATURE';threshold=-20;enabled=$true}
$alert=Call-Service 2 "$m/forecast-alerts" $rule
try {
    $null=Call-Service 2 "$m/forecast-risks/check" @{}
    $notice=Call-Service 2 "environment/notifications?farmId=$p"|Where-Object title -eq $rule.name
    if(!$notice){throw 'Notification missing'}
    Log-Line "MS2 · $($notice.message)"
} finally {
    $route="$m/forecast-alerts/$($alert.id)"
    $rule.version=(Call-Service 2 $route).version
    $rule.enabled=$false
    $null=Call-Service 2 $route $rule PUT
}
if(!$t -or !$kc){throw 'No planting'}
$source=Call-Service 5 water-sources @{farmId=$f;name='Gateway test basin';type='BASIN';region='Kairouan';hasStorage=$true;capacityM3=200;currentLevelM3=100}
Log-Line "MS5 · test basin starts with 100 m³"
$plan=Call-Service 4 water-estimates/week @{plantingId=$t;startDate=$today;days=7}
Log-Line "MS4 · 7-day plan from MS2 weather and MS3 planting · $($plan.totals.grossM3) m³ gross"
Start-Sleep 6
$budget=Call-Service 5 "water-supply-status?farmId=$f"
$planDays=$budget.storageProjection.confirmedOnly.days
Log-Line "MS4 → MS5 · $($planDays.Count) projected days · first day $($planDays[0].useM3) m³"
$day=Call-Service 4 water-plans @{plotId=$p;date=$today;et0=$null;kc=$kc;efficiency=0.8}
Log-Line "MS4 · $($day.et0Source) ET₀ $($day.et0Mm) mm · daily gross $($day.grossM3) m³"
Start-Sleep 6
$d=Call-Service 5 water-deliveries @{farmId=$f;expectedDate=$today;expectedVolumeM3=10}
$done=Call-Service 5 "water-deliveries/$($d.id)/received" @{receivedDate=$today;volumeM3=10} PATCH
Log-Line "MS5 · test delivery confirmed · +10 m³"
$r=Call-Service 6 irrigation-records @{plotId=$p;date=$today;volumeM3=2;note='Gateway test only - no physical irrigation'}
Log-Line "MS6 · test irrigation saved · 2 m³ · $($r.id)"
Start-Sleep 7
$rec=Call-Service 5 "irrigation-receipts/$($r.id)"
if($rec.recordId -ne $r.id){throw 'Receipt mismatch'}
Log-Line "MS6 → MS5 · matched receipt $($rec.recordId)"
$stats=(Call-Service 6 "irrigation-analytics?plotId=$p&from=$today&to=$today").days[0]
Log-Line "MS4 → MS6 · planned $($stats.plannedGrossM3) m³ · recorded $($stats.recordedM3) m³ · difference $($stats.differenceM3) m³"
$stock=(Call-Service 5 "water-supply-status?farmId=$f").storageProjection.confirmedOnly.days[0]
Log-Line "MS5 · $($stock.useKind) · 100 + $($stock.inflowM3) - $($stock.useM3) = $($stock.stockM3) m³"
if($stock.stockM3 -ne 108 -or $stats.recordedM3 -ne 2 -or [math]::Abs($stats.plannedGrossM3-$day.grossM3) -gt 0.001){throw 'Totals differ'}
$season=Call-Service 5 "seasonal-water-budget?plantingId=$t&months=3"
Log-Line "MS5 · seasonal budget $($season.status) · $($season.climateSource)"
if($planDays.Count -ne 7 -or $season.status -ne 'AVAILABLE'){throw 'Weekly or seasonal budget missing'}
$low=Call-Service 5 storage-readings @{farmId=$f;volumeM3=0}
$shortage=Call-Service 5 "water-supply-status?farmId=$f"
$first=$shortage.storageProjection.confirmedOnly.days[0]
$uncovered=$shortage.storageProjection.confirmedOnly.firstUncoveredDate
if(!$uncovered -or $first.inflowM3 -ne 0 -or $first.useM3 -ne 0){throw 'Shortage or reading cutoff failed'}
Log-Line "PASS · empty basin first uncovered on $uncovered · earlier activity excluded"
$yesterday=([datetime]::ParseExact($today,'yyyy-MM-dd',$null)).AddDays(-1).ToString('yyyy-MM-dd')
$late=Call-Service 5 water-deliveries @{farmId=$f;expectedDate=$yesterday;expectedVolumeM3=15}
$turn=(Call-Service 5 "water-supply-status?farmId=$f").deliveries|Where-Object id -eq $late.id
if($turn.daysLate -lt 1){throw 'Late delivery not identified'}
Log-Line "PASS · $($turn.status) · $($turn.daysLate) day late"
$unknown=Call-Service 6 irrigation-records @{plotId=$p;date=$yesterday;durationMin=15;note='Quantity unknown'}
if($unknown.volumeKind -ne 'UNKNOWN'){throw 'Unknown quantity treated as known'}
Log-Line 'PASS · unknown volume preserved'
$null=Call-Service 6 "irrigation-records/$($unknown.id)" $null DELETE
$null=Call-Service 6 "irrigation-records/$($r.id)" @{plotId=$p;date=$today;volumeM3=3;note='Corrected'} PUT
Start-Sleep 4
$after=(Call-Service 5 "water-supply-status?farmId=$f").storageProjection.confirmedOnly.days[0]
if($after.useM3 -ne 0){throw 'Earlier entry double counted'}
Log-Line 'PASS · correction to earlier entry does not reduce reading'
$null=Call-Service 1 "plots/$p/archived" @{archived=$true} PATCH
if(Call-Service 2 'environment/farms'|Where-Object id -eq $p){throw 'Archived plot still visible'}
$null=Call-Service 1 "plots/$p/archived" @{archived=$false} PATCH
Log-Line 'PASS · archived plot hidden and restored'

Assert-Isolated
try {
    docker compose -p $project -f Backend/docker-compose.yml stop -t 12 ms5
    if($LASTEXITCODE){throw 'Cannot pause MS5'}
    $entry=Call-Service 6 irrigation-records @{plotId=$p;date=$today;volumeM3=1;note='Consumer recovery'}
    $queued=$false
    for($n=0;$n -lt 12;$n++){
        $rows=docker exec aquawise-validation-rabbitmq-1 rabbitmqctl -q list_queues name consumers messages_ready
        if($rows -match '^ms5\.irrigation\s+0\s+[1-9]'){ $queued=$true;break }
        Start-Sleep 2
    }
    if(!$queued){throw 'No pending irrigation message observed'}
    Log-Line "MS5 stopped · pending message visible for MS6 entry $($entry.id)"
} finally {
    docker compose -p $project -f Backend/docker-compose.yml start ms5
}
$restored=$false
for($n=0;$n -lt 60;$n++){
    Start-Sleep 3
    $resp=Invoke-WebRequest "$base/ms5/api/v1/irrigation-receipts/$($entry.id)" -Headers $h -SkipHttpErrorCheck -TimeoutSec 15
    if($resp.StatusCode -eq 200 -and ($resp.Content|ConvertFrom-Json).recordId -eq $entry.id){$restored=$true;break}
}
if(!$restored){throw 'Receipt missing after MS5 restart'}
Log-Line "PASS · matched receipt after MS5 restart · $($entry.id)"

$paths=@("ms1/api/v1/plots/$p","ms2/api/v1/environment/farms/$p/forecast-alerts","ms3/api/v1/plantings?plotId=$p","ms4/api/v1/water-estimates/week?plotId=$p","ms5/api/v1/water-supply-status?farmId=$f","ms6/api/v1/irrigation-analytics?plotId=$p&from=$today&to=$today")
foreach($name in 'farmer','farmer2','viewer','anonymous'){
$ErrorActionPreference='Stop'
$u=(Get-Content Documentation/aquawise-realm.json -Raw|ConvertFrom-Json).users|Where-Object username -eq $name
if($name -eq "anonymous"){$h=@{}}else{$a=Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8180/realms/aquawise/protocol/openid-connect/token' -Body @{client_id='aquawise-postman';grant_type='password';username=$u.username;password=$u.credentials[0].value}
$h=@{Authorization="Bearer $($a.access_token)"}
}
$base='http://127.0.0.1:18080'

$codes=foreach($path in $paths){(Invoke-WebRequest "$base/$path" -Headers $h -SkipHttpErrorCheck -TimeoutSec 12).StatusCode}
"$name $codes"
$expected=@{farmer=200;farmer2=403;viewer=403;anonymous=401}
if(@($codes|Where-Object {$_ -ne $expected[$name]}).Count){throw "Unexpected access for $name"}
if($name -eq 'farmer'){1..6|ForEach-Object {"MS$_ hello "+(Invoke-WebRequest "$base/ms$_/hello" -Headers $h -SkipHttpErrorCheck).StatusCode};Invoke-RestMethod "$base/leaf/health" -Headers $h|ConvertTo-Json -Compress}
}