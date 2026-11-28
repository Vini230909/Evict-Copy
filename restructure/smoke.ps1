# Boots real dedicated servers with the built plugin and writes down what a restructure must not change:
#   - the hub starts, lists every console and player command, and builds the map from a fixed seed;
#   - a match server starts from a handshake file and builds the same map on world load;
#   - that world, sent the way a joining player gets it, arrives intact on a server without the plugin.
# Compare the file it writes before a step and after it.
#
#   pwsh restructure/smoke.ps1 -Out restructure/smoke-now.txt
param([string]$Out = '', [string]$Version = 'v157.4', [long]$Seed = 20261128)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$jdk = $env:JAVA_HOME
if (-not $jdk) {
    $jdk = (Get-ChildItem "$env:USERPROFILE/.vscode/extensions/redhat.java-*/jre/*" | Select-Object -First 1).FullName
}
$cache = Join-Path $repo '.gradle/server-cache'
$testRoot = Join-Path $repo "build/smoke/$([guid]::NewGuid())"
New-Item -ItemType Directory -Force $cache, $testRoot | Out-Null
$plugin = Join-Path $repo 'build/libs/EvictMapGenerator.jar'
if (-not (Test-Path $plugin)) { throw 'Build the plugin jar first.' }
$server = Join-Path $cache "server-$Version.jar"
if (-not (Test-Path $server)) {
    Invoke-WebRequest -Uri "https://github.com/Anuken/Mindustry/releases/download/$Version/server-release.jar" -OutFile $server
}

function Invoke-Server([string]$folder, [string[]]$commands, [bool]$matchServer = $false) {
    New-Item -ItemType Directory -Force $folder | Out-Null
    $start = New-Object System.Diagnostics.ProcessStartInfo
    $start.FileName = "$jdk/bin/java.exe"
    $start.ArgumentList.Add('--enable-native-access=ALL-UNNAMED')
    if ($matchServer) { $start.ArgumentList.Add('-Devict.duelWorker=true') }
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
        if (-not $process.WaitForExit(120000)) { $process.Kill(); throw 'Dedicated server timed out.' }
        $log = $stdout.Result + $stderr.Result
        $log | Set-Content -LiteralPath (Join-Path $folder 'smoke.log')
        if ($process.ExitCode -ne 0 -or $log -match '\[E\]|NoClassDefFoundError|Exception') {
            throw "Dedicated server failed in $folder`n$log"
        }
        return $log
    } finally {
        if (-not $process.HasExited) { $process.Kill() }
        $process.Dispose()
    }
}

function Install-Plugin([string]$folder) {
    New-Item -ItemType Directory -Force "$folder/config/mods", "$folder/config/maps" | Out-Null
    Copy-Item -LiteralPath $plugin -Destination "$folder/config/mods/EvictMapGenerator.jar"
    Copy-Item -LiteralPath "$fixture/config/maps/integration.msav" -Destination "$folder/config/maps/integration.msav"
}

# One line for the whole world: its size, its cores, and a checksum over every tile's floor, ore, block and team.
$fingerprint = 'js (function(){var h=new java.util.zip.CRC32();var w=Vars.world.width(),hh=Vars.world.height();var cores=0;for(var i=0;i<w*hh;i++){var t=Vars.world.tiles.geti(i);var s=t.floorID()+","+t.overlayID()+","+t.blockID()+","+t.getTeamID()+";";h.update(new java.lang.String(s).getBytes());if(t.block() instanceof Packages.mindustry.world.blocks.storage.CoreBlock&&t.isCenter())cores++;}new Fi("world.txt").writeString("size "+w+"x"+hh+", cores "+cores+", tiles "+h.getValue());Log.info("__WORLD__ "+h.getValue());})()'

function Read-World([string]$folder, [string]$log) {
    if ($log -notmatch '__WORLD__ \d+') { throw "No map fingerprint in $folder.`n$log" }
    return (Get-Content "$folder/world.txt" -Raw).Trim()
}

# A plain 1024x1024 map with two cores, made without the plugin: something to host.
$fixture = Join-Path $testRoot 'fixture'
$makeMap = 'js (function(){Vars.world.loadGenerator(1024,1024,cons(function(t){t.fill();for(var i=0;i<1024*1024;i++){t.geti(i).setFloor(Blocks.stone);}t.get(400,400).setBlock(Blocks.coreShard,Team.sharded,0);t.get(600,600).setBlock(Blocks.coreShard,Team.crux,0);}));var tags=new StringMap();tags.put("name","integration");SaveIO.write(new Fi("config/maps/integration.msav"),tags);Log.info("__MAP_WRITTEN__");})()'
$fixtureLog = Invoke-Server $fixture @('config port 16581', 'host Fork pvp', $makeMap)
if ($fixtureLog -notmatch '__MAP_WRITTEN__') { throw 'Could not make the fixture map.' }

# --- The hub: every command, and the map built by the console's "oregen gen <seed>". ---
$hub = Join-Path $testRoot 'hub'
Install-Plugin $hub
$listCommands = 'js (function(){var out=[];Packages.mindustry.server.ServerControl.instance.handler.getCommandList().each(function(c){out.push("console "+c.text+" "+c.paramText+" | "+c.description);});Vars.netServer.clientCommands.getCommandList().each(function(c){out.push("player "+c.text+" "+c.paramText+" | "+c.description);});new Fi("commands.txt").writeString(out.join("\n"));Log.info("__COMMANDS__ "+out.length);})()'
$hubLog = Invoke-Server $hub @('config port 16582', 'host integration pvp', "oregen gen $Seed", $listCommands, $fingerprint)
if ($hubLog -notmatch 'Loaded\. Code revision') { throw "The plugin did not load on the hub.`n$hubLog" }
if ($hubLog -notmatch '__COMMANDS__ \d+') { throw "No command list.`n$hubLog" }
$hubWorld = Read-World $hub $hubLog

# --- A match server: started from a handshake, the map built on world load, the world written for a client. ---
$match = Join-Path $testRoot 'match-server'
Install-Plugin $match
@('mode=training', 'label=Smoke test', 'team.count=1', 'team.1=smoke-test-player',
    'name.smoke-test-player=Tester', 'hub.ip=127.0.0.1', 'hub.port=6567') |
    Set-Content -LiteralPath "$match/duel.properties"

# A patch file the removed Nerf rebalance left behind: the hub deletes it before every launch. Left in place,
# the game would load it and the match would be rebalanced without anyone asking.
$leftover = "name: leftover`nblock: {`n  overdrive-dome: {`n    speedBoost: 1.5`n  }`n}`n"
foreach ($patches in @("$match/config/patches", "$match/config/assets/patches")) {
    New-Item -ItemType Directory -Force $patches | Out-Null
    Set-Content -LiteralPath "$patches/extinction-nerf.hjson" -Value $leftover
    Set-Content -LiteralPath "$patches/someone-elses.hjson" -Value '# not ours'
}
$helper = Join-Path $testRoot 'RemoveLeftover.java'
@'
import java.io.File;
public class RemoveLeftover {
    public static void main(String[] args) throws Exception {
        Class<?> folder;
        try { folder = Class.forName("Extinction.matches.WorkerFolder"); }
        catch (ClassNotFoundException moved) { folder = Class.forName("Extinction.WorkerFolder"); }
        folder.getMethod("removeLeftoverNerfPatch", File.class).invoke(null, new File(args[0]));
    }
}
'@ | Set-Content -LiteralPath $helper
& "$jdk/bin/java.exe" --class-path "$plugin;$server" $helper "$match/config"
if ($LASTEXITCODE -ne 0) { throw 'The leftover-patch clean-up failed.' }
foreach ($patches in @("$match/config/patches", "$match/config/assets/patches")) {
    if (Test-Path "$patches/extinction-nerf.hjson") { throw "The leftover patch survived in $patches." }
    if (-not (Test-Path "$patches/someone-elses.hjson")) { throw "The clean-up deleted a file that is not ours in $patches." }
    Remove-Item -LiteralPath "$patches/someone-elses.hjson"
}

$transfer = 'js (function(){var p=Player.create();p.team(Team.sharded);Packages.mindustry.net.NetworkIO.writeWorld(p,new java.io.FileOutputStream("world.bin"));Log.info("__WORLD_WRITTEN__");})()'
$countPatches = 'js (function(){var n;try{n=Vars.state.patcher.patches.size;}catch(e){n=Vars.state.data.getPatches().size;}Log.info("__PATCHES__ "+n);})()'
$matchCommands = @('config port 16583', "oregen seed $Seed", 'host integration pvp', $fingerprint, $countPatches, $transfer)
$matchLog = Invoke-Server $match $matchCommands $true
if ($matchLog -notmatch 'Loaded\. Code revision') { throw "The plugin did not load on the match server.`n$matchLog" }
if ($matchLog -notmatch '__WORLD_WRITTEN__') { throw "The match server did not write its world.`n$matchLog" }
if ($matchLog -notmatch '__PATCHES__ 0') { throw "The match server loaded a content patch.`n$matchLog" }
$matchWorld = Read-World $match $matchLog

# The same folder started again, the way the hub reuses a port's folder for the next match.
Copy-Item -LiteralPath "$match/smoke.log" -Destination "$match/first-start.log"
$againLog = Invoke-Server $match $matchCommands $true
if ($againLog -notmatch '__PATCHES__ 0') { throw "The reused match server loaded a content patch.`n$againLog" }
$againWorld = Read-World $match $againLog

# --- A server without the plugin loads that world the way a joining player would. ---
$client = Join-Path $testRoot 'client'
New-Item -ItemType Directory -Force $client | Out-Null
Copy-Item -LiteralPath "$match/world.bin" -Destination "$client/world.bin"
$receive = 'js (function(){Vars.player=Player.create();Packages.mindustry.net.NetworkIO.loadWorld(new java.io.FileInputStream("world.bin"));Log.info("__WORLD_LOADED__");})()'
$clientLog = Invoke-Server $client @($receive, $fingerprint)
if ($clientLog -notmatch '__WORLD_LOADED__') { throw "The plain server did not load the transferred world.`n$clientLog" }
$clientWorld = Read-World $client $clientLog

$report = @(
    "seed $Seed",
    "hub, console generation:        $hubWorld",
    "match server, world-load path:  $matchWorld",
    "match server, folder reused:    $againWorld",
    "client after world transfer:    $clientWorld"
)
# The commands as registered: that order is the order the console's help prints, so it is kept beside the sorted list.
$commands = Get-Content "$hub/commands.txt"
foreach ($kind in @('console', 'player')) {
    $names = $commands | Where-Object { $_ -like "$kind *" } | ForEach-Object { ($_ -split ' ')[1] }
    $report += "$kind commands in the order they are registered: $($names -join ' ')"
}
$report += $commands | Sort-Object
if ($Out) { $report | Set-Content -LiteralPath $Out -Encoding utf8 }
Write-Output ($report | Select-Object -First 5)
Write-Output "PASS: hub and match server booted, leftover patch removed, world transferred, $($commands.Count) commands listed. Logs: $testRoot"
