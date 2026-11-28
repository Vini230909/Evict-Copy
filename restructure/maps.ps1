# Builds the map from many seeds on a real hub, under several sets of settings and on two world sizes, and
# writes one line per map: the checksum over every tile, the hex list handed to the round, the generator's own
# counts and its sync line. The same seed with the same settings must give the same line, before a step and
# after it. Which list is there to reach which part of the generator is in restructure/PLAN.md, step 4d.
#
#   pwsh restructure/maps.ps1 -Out restructure/maps-now.txt
param([string]$Out = '', [string]$Plugin = '', [string]$Version = 'v157.4')
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$jdk = $env:JAVA_HOME
if (-not $jdk) {
    $jdk = (Get-ChildItem "$env:USERPROFILE/.vscode/extensions/redhat.java-*/jre/*" | Select-Object -First 1).FullName
}
$cache = Join-Path $repo '.gradle/server-cache'
$testRoot = Join-Path $repo "build/maps/$([guid]::NewGuid())"
New-Item -ItemType Directory -Force $cache, $testRoot | Out-Null
if (-not $Plugin) { $Plugin = Join-Path $repo 'build/libs/EvictMapGenerator.jar' }
if (-not (Test-Path $Plugin)) { throw 'Build the plugin jar first.' }
$server = Join-Path $cache "server-$Version.jar"
if (-not (Test-Path $server)) {
    Invoke-WebRequest -Uri "https://github.com/Anuken/Mindustry/releases/download/$Version/server-release.jar" -OutFile $server
}

$unequal = @(
    'wall.fullPercent=40', 'wall.smallPercent=30', 'wall.openPercent=20', 'wall.passagePercent=10',
    'water.patchAttemptsPerHex=2.5', 'water.normalPatchTiles=5', 'water.largePatchTiles=12',
    'water.largePatchChancePercent=40',
    'ore.copper.scale=30.94', 'ore.copper.threshold=0.72', 'ore.copper.octaves=4.10', 'ore.copper.falloff=0.03',
    'ore.lead.scale=28.44', 'ore.lead.threshold=0.73', 'ore.lead.octaves=4.10', 'ore.lead.falloff=0.06',
    'ore.scrap.scale=25.95', 'ore.scrap.threshold=0.73', 'ore.scrap.octaves=3.34', 'ore.scrap.falloff=0.07',
    'ore.coal.scale=25.95', 'ore.coal.threshold=0.73', 'ore.coal.octaves=2.71', 'ore.coal.falloff=0.10',
    'ore.titanium.scale=28.44', 'ore.titanium.threshold=0.76', 'ore.titanium.octaves=2.98', 'ore.titanium.falloff=0.02',
    'ore.thorium.scale=30.94', 'ore.thorium.threshold=0.78', 'ore.thorium.octaves=3.20', 'ore.thorium.falloff=0.04'
)

# Each list is one server start. The first seed of a list is built twice: on world load, and again last through
# the console; both must give the same map.
$runs = @(
    @{ Name = 'default settings'; Width = 1024; Height = 1024; Settings = @()
       Seeds = @(1, 2, 3, 7, 15, 21, 42, 55, 79, 116, 174, 183, 206, 232, 123456789, 9876543210, -20261128) },
    @{ Name = 'unequal walls, changed water and ores'; Width = 1024; Height = 1024; Settings = $unequal
       Seeds = @(1, 3, 42, 55, 20261128, 9876543210) },
    @{ Name = 'closed walls, one big water patch, copper everywhere, no thorium'; Width = 1024; Height = 1024
       Settings = @('wall.fullPercent=50', 'wall.smallPercent=50', 'wall.openPercent=0', 'wall.passagePercent=0',
           'water.patchAttemptsPerHex=0.5', 'water.normalPatchTiles=1', 'water.largePatchChancePercent=100',
           'water.largePatchTiles=64', 'ore.copper.threshold=0', 'ore.thorium.threshold=1')
       Seeds = @(1, 3, 55) },
    @{ Name = 'open walls, no water'; Width = 1024; Height = 1024
       Settings = @('wall.fullPercent=0', 'wall.smallPercent=0', 'wall.openPercent=100', 'wall.passagePercent=0',
           'water.patchAttemptsPerHex=0', 'water.largePatchChancePercent=0')
       Seeds = @(1, 3) },
    @{ Name = 'the smallest world that fits, not square'; Width = 617; Height = 611; Settings = $unequal
       Seeds = @(1, 3, 55) },
    @{ Name = 'a world one tile too narrow'; Width = 616; Height = 611; Settings = @(); Seeds = @(1); Refused = $true }
)

function Invoke-Server([string]$folder, [string[]]$commands, [bool]$errorsExpected = $false) {
    New-Item -ItemType Directory -Force $folder | Out-Null
    $start = New-Object System.Diagnostics.ProcessStartInfo
    $start.FileName = "$jdk/bin/java.exe"
    $start.ArgumentList.Add('--enable-native-access=ALL-UNNAMED')
    $start.ArgumentList.Add('-jar')
    $start.ArgumentList.Add($server)
    $start.WorkingDirectory = $folder
    $start.UseShellExecute = $false
    $start.CreateNoWindow = $true
    $start.RedirectStandardInput = $true
    $start.RedirectStandardOutput = $true
    $start.RedirectStandardError = $true
    $process = [System.Diagnostics.Process]::Start($start)
    $stdout = $process.StandardOutput.ReadToEndAsync()
    $stderr = $process.StandardError.ReadToEndAsync()
    try {
        foreach ($command in $commands) { $process.StandardInput.WriteLine($command) }
        $process.StandardInput.WriteLine('exit')
        if (-not $process.WaitForExit(600000)) { $process.Kill(); throw 'Dedicated server timed out.' }
        $log = $stdout.Result + $stderr.Result
        $log | Set-Content -LiteralPath (Join-Path $folder 'maps.log')
        if ($process.ExitCode -ne 0) { throw "Dedicated server failed in $folder`n$log" }
        if (-not $errorsExpected -and $log -match '\[E\]|NoClassDefFoundError|Exception') {
            throw "Dedicated server logged an error in $folder`n$log"
        }
        return $log
    } finally {
        if (-not $process.HasExited) { $process.Kill() }
        $process.Dispose()
    }
}

# A plain stone map of the wanted size with two cores, made without the plugin: something to host.
$fixtures = @{}
function Get-Fixture([int]$width, [int]$height) {
    $key = "${width}x${height}"
    if (-not $fixtures.ContainsKey($key)) {
        $folder = Join-Path $testRoot "fixture-$key"
        $makeMap = 'js (function(){Vars.world.loadGenerator(__W__,__H__,cons(function(t){t.fill();for(var i=0;i<__W__*__H__;i++){t.geti(i).setFloor(Blocks.stone);}t.get(400,400).setBlock(Blocks.coreShard,Team.sharded,0);t.get(600,600).setBlock(Blocks.coreShard,Team.crux,0);}));var tags=new StringMap();tags.put("name","integration");SaveIO.write(new Fi("config/maps/integration.msav"),tags);Log.info("__MAP_WRITTEN__");})()'
        $makeMap = $makeMap.Replace('__W__', "$width").Replace('__H__', "$height")
        $log = Invoke-Server $folder @('config port 16591', 'host Fork pvp', $makeMap)
        if ($log -notmatch '__MAP_WRITTEN__') { throw "Could not make the $key fixture map." }
        $fixtures[$key] = "$folder/config/maps/integration.msav"
    }
    return $fixtures[$key]
}

# The world as it is now, as one line in worlds.txt. LABEL is replaced per map.
$tiles = 'js (function(){var w=Vars.world.width(),hh=Vars.world.height();var bb=java.nio.ByteBuffer.allocate(w*hh*7);var cores=0;for(var i=0;i<w*hh;i++){var t=Vars.world.tiles.geti(i);bb.putShort(t.floorID());bb.putShort(t.overlayID());bb.putShort(t.blockID());bb.put(t.getTeamID());if(t.block() instanceof Packages.mindustry.world.blocks.storage.CoreBlock&&t.isCenter())cores++;}var h=new java.util.zip.CRC32();h.update(bb.array());new Fi("worlds.txt").writeString("LABEL|size "+w+"x"+hh+", cores "+cores+", tiles "+h.getValue()+"\n",true);Log.info("__WORLD__ LABEL");})()'
# The hex list the generator handed to the round: found as the field "locationHexes" of one of the plugin's parts.
$hexes = 'js (function(){var main=null;Vars.mods.list().each(function(m){if(m.main!=null&&m.main.getClass().getName().startsWith("Extinction."))main=m.main;});function fieldOf(o,name){var c=o.getClass();while(c!=null){try{var f=c.getDeclaredField(name);f.setAccessible(true);return f.get(o);}catch(e){c=c.getSuperclass();}}return null;}var list=null;var fs=main.getClass().getDeclaredFields();for(var i=0;i<fs.length&&list==null;i++){fs[i].setAccessible(true);var v=fs[i].get(main);var ours=false;try{ours=v.getClass().getName().startsWith("Extinction.");}catch(e){}if(!ours)continue;list=fieldOf(v,"locationHexes");}if(list==null){Log.info("__HEXES__ LABEL not-found");return;}var s="";for(var j=0;j<list.size();j++){var h=list.get(j);s+=h.col+","+h.row+","+h.x+","+h.y+","+h.protectedSides+";";}var c=new java.util.zip.CRC32();c.update(new java.lang.String(s).getBytes());Log.info("__HEXES__ LABEL "+list.size()+" hexes, checksum "+c.getValue());})()'

$report = @()
$count = 0
$port = 16592
foreach ($run in $runs) {
    $folder = Join-Path $testRoot ("run-" + $port)
    New-Item -ItemType Directory -Force "$folder/config/mods", "$folder/config/maps" | Out-Null
    Copy-Item -LiteralPath $Plugin -Destination "$folder/config/mods/EvictMapGenerator.jar"
    Copy-Item -LiteralPath (Get-Fixture $run.Width $run.Height) -Destination "$folder/config/maps/integration.msav"
    if ($run.Settings.Count -gt 0) {
        $run.Settings | Set-Content -LiteralPath "$folder/config/evict-map-generator.properties"
    }
    $first = $run.Seeds[0]
    $report += "$($run.Name), $($run.Width)x$($run.Height):"

    if ($run.Refused) {
        $log = Invoke-Server $folder @("config port $port", "oregen seed $first", 'host integration pvp') $true
        $port++
        if ($log -match 'Done\. seed=') { throw "A map was built on a world that is too small.`n$log" }
        $refusal = @($log -split "`r?`n" | Where-Object { $_ -match 'Base map is too small' } |
            ForEach-Object { $_ -replace '^\[[^\]]*\] ', '' })
        if ($refusal.Count -eq 0) { throw "The too-small world was not refused.`n$log" }
        $report += $refusal | ForEach-Object { "  $_" }
        continue
    }

    # World load builds the first seed; then every other seed through the console, and the first seed once more.
    $ordered = @("$first(world-load)")
    $commands = @("config port $port", "oregen seed $first", 'host integration pvp')
    $commands += $hexes.Replace('LABEL', "$first(world-load)"), $tiles.Replace('LABEL', "$first(world-load)")
    foreach ($seed in (@($run.Seeds | Select-Object -Skip 1) + $first)) {
        $ordered += "$seed"
        $commands += "oregen gen $seed", $hexes.Replace('LABEL', "$seed"), $tiles.Replace('LABEL', "$seed")
    }
    $commands += 'js Log.info("__STATUS_BEGIN__")', 'oregen', 'js Log.info("__STATUS_END__")'
    $port++
    $log = Invoke-Server $folder $commands
    if ($log -notmatch 'Loaded\. Code revision') { throw "The plugin did not load.`n$log" }

    $worlds = @{}
    foreach ($line in (Get-Content "$folder/worlds.txt")) { $label, $world = $line -split '\|', 2; $worlds[$label] = $world }

    # Walk the log in order: the counts, the sync line and the hex list of a map all come before its __WORLD__ line.
    $rows = @{}
    $counts = ''; $sync = ''; $hexLine = ''; $inStatus = $false; $status = @()
    foreach ($line in ($log -split "`r?`n")) {
        if ($line -match '__STATUS_BEGIN__') { $inStatus = $true; continue }
        if ($line -match '__STATUS_END__') { $inStatus = $false; continue }
        if ($inStatus) { $status += ($line -replace '^\[[^\]]*\] ', ''); continue }
        if ($line -match 'Done\. seed=-?\d+ (normalHexes=.*?oreFallbackRepairs=\d+)') { $counts = $Matches[1] }
        elseif ($line -match '(Synced generated terrain[^\r\n]*|Skipped per-tile client sync[^\r\n]*)') { $sync = $Matches[1] }
        elseif ($line -match '__HEXES__ \S+ (.*)$') { $hexLine = $Matches[1] }
        elseif ($line -match '__WORLD__ (\S+)') {
            $label = $Matches[1]
            if (-not $worlds.ContainsKey($label)) { throw "No world line for $label.`n$log" }
            $rows[$label] = @{ Map = "$($worlds[$label]) | $hexLine | $counts"; Sync = $sync }
            $counts = ''; $sync = ''; $hexLine = ''
        }
    }
    foreach ($label in $ordered) {
        if (-not $rows.ContainsKey($label)) { throw "No map for seed $label in '$($run.Name)'.`n$log" }
        if ($rows[$label].Map -match 'not-found|\| +\|| \| $') { throw "Incomplete line for seed ${label}: $($rows[$label].Map)" }
        $report += "  seed ${label}: $($rows[$label].Map) | $($rows[$label].Sync)"
        $count++
    }
    if ($rows["$first(world-load)"].Map -ne $rows["$first"].Map) {
        throw "Seed $first gives one map on world load and another through the console in '$($run.Name)':`n  $($rows["$first(world-load)"].Map)`n  $($rows["$first"].Map)"
    }
    $report += $status | Where-Object { $_.Trim() -and $_ -ne '[I] undefined' } | ForEach-Object { "  status: $_" }
}

if ($Out) { $report | Set-Content -LiteralPath $Out -Encoding utf8 }
Write-Output $report
Write-Output "PASS: $count maps built, and the first seed of every list is the same map on world load and through the console. Logs: $testRoot"
