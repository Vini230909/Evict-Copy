# Plays the same scripted rounds on two jars of the plugin, on real dedicated servers, and compares, byte for
# byte, one transcript per scene: every chat line with its reader, every log line, and after each step every
# field of the round's state, every hex that is not plain Fallen and every player's team.
# Prints one line per scene and ends with PASS or FAIL; exit code 1 when a scene differs or does not run.
#
#   pwsh tests/round/compare.ps1                        old jar: built from the commit before step 4e
#   pwsh tests/round/compare.ps1 -OldCommit <commit>    old jar: built from that commit
#   pwsh tests/round/compare.ps1 -Old <jar> -New <jar>  two jars that are already built
#
# The new jar is build/libs/EvictMapGenerator.jar unless given. An old jar built here is kept in
# build/round/before-<commit>/ and used again on the next run. Java is $env:JAVA_HOME, else VSCode's.
# The scenes are tests/round/scenes/*.js, played by tests/round/drive.js; what they cover and what they cannot
# see is in restructure/PLAN.md, step 4e, "Proving a round". Game version v157.4, ports 16700 to 16712.
param(
    [string]$OldCommit = '70fbfa0545c6306e1d7203eec37665f539c88c0a',
    [string]$Old = '',
    [string]$New = ''
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$jdk = $env:JAVA_HOME
if (-not $jdk) {
    $jdk = (Get-ChildItem "$env:USERPROFILE/.vscode/extensions/redhat.java-*/jre/*" | Select-Object -First 1).FullName
}
$version = 'v157.4'
$cache = Join-Path $repo '.gradle/server-cache'
$server = Join-Path $cache "server-$version.jar"
$firstPort = 16700

# One scene is one server start. A match server gets the handshake file the hub would have written for it.
$players = @('name.uuid-alice=alice', 'name.uuid-bob=bob', 'name.uuid-carol=carol', 'name.uuid-dave=dave')
$scenes = @(
    @{ Name = 'hub-round' },
    @{ Name = 'hub-extinction' },
    @{ Name = 'match-1v1'; Handshake = @('mode=1v1', 'team.count=2', 'team.1=uuid-alice', 'team.2=uuid-bob') },
    @{ Name = 'match-ffa'; Handshake = @('mode=ffa', 'team.count=3', 'team.1=uuid-alice', 'team.2=uuid-bob', 'team.3=uuid-carol') },
    @{ Name = 'match-teams'; Handshake = @('mode=teams', 'team.count=2', 'team.1=uuid-alice,uuid-bob', 'team.2=uuid-carol,uuid-dave') },
    @{ Name = 'match-sandbox'; Handshake = @('mode=sandbox', 'team.count=1', 'team.1=uuid-alice') }
)

# A scene ends itself; a server that is still up after this long is killed and the scene counts as not run.
$sceneLimitSeconds = 600

# Runs a program and waits for it; returns its exit code, its output goes into $logFile.
function Invoke-Program([string]$file, [string[]]$arguments, [string]$folder, [string]$logFile) {
    $start = New-Object System.Diagnostics.ProcessStartInfo
    $start.FileName = $file
    foreach ($argument in $arguments) { $start.ArgumentList.Add($argument) }
    $start.WorkingDirectory = $folder
    $start.UseShellExecute = $false
    $start.CreateNoWindow = $true
    $start.RedirectStandardOutput = $true
    $start.RedirectStandardError = $true
    $start.EnvironmentVariables['JAVA_HOME'] = $jdk
    $process = [System.Diagnostics.Process]::Start($start)
    try {
        $stdout = $process.StandardOutput.ReadToEndAsync()
        $stderr = $process.StandardError.ReadToEndAsync()
        $process.WaitForExit()
        ($stdout.Result + $stderr.Result) | Set-Content -LiteralPath $logFile
        return $process.ExitCode
    } finally {
        $process.Dispose()
    }
}

# The old jar: the plugin as it was at $commit, built once and kept.
function Get-JarOfCommit([string]$commit) {
    $hash = (& git -C $repo rev-parse --verify "$commit^{commit}")
    if ($LASTEXITCODE -ne 0) { throw "No such commit: $commit" }
    $hash = $hash.Trim()
    $folder = Join-Path $repo "build/round/before-$hash"
    $jar = Join-Path $folder 'build/libs/EvictMapGenerator.jar'
    if (Test-Path $jar) { return $jar }

    Write-Host "Building the old jar from commit $hash (once; kept in build/round/before-$hash) ..."
    New-Item -ItemType Directory -Force $folder | Out-Null
    $archive = Join-Path $repo "build/round/before-$hash.zip"
    & git -C $repo archive --format=zip -o $archive $hash
    if ($LASTEXITCODE -ne 0) { throw "Could not read the source of commit $hash." }
    Expand-Archive -LiteralPath $archive -DestinationPath $folder -Force
    Remove-Item -LiteralPath $archive
    $log = Join-Path $repo "build/round/before-$hash.build.log"
    $code = Invoke-Program (Join-Path $folder 'gradlew.bat') @('jar', '--console=plain', '-q') $folder $log
    if ($code -ne 0 -or -not (Test-Path $jar)) { throw "The old jar did not build - see $log" }
    return $jar
}

function Get-JarNote([string]$jar) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
    try {
        if ($zip.Entries | Where-Object { $_.FullName -eq 'Extinction/round/Elimination.class' }) {
            return 'has Elimination'
        }
        return 'has no Elimination'
    } finally {
        $zip.Dispose()
    }
}

# Starts a dedicated server in $folder and types $commands into its console. It is not told to exit: a scene
# ends the server itself. Returns what Wait-Server needs.
function Start-Server([string]$folder, [string[]]$commands, [bool]$matchServer) {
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
    $run = @{
        Process = $process
        Folder  = $folder
        Stdout  = $process.StandardOutput.ReadToEndAsync()
        Stderr  = $process.StandardError.ReadToEndAsync()
    }
    foreach ($command in $commands) { $process.StandardInput.WriteLine($command) }
    $process.StandardInput.Flush()
    return $run
}

# Waits for a server to end, writes its console into server.log and returns the log; $null when it had to be killed.
function Wait-Server($run, [int]$seconds) {
    $process = $run.Process
    try {
        $ended = $process.WaitForExit($seconds * 1000)
        if (-not $ended) { $process.Kill(); $process.WaitForExit() }
        $log = $run.Stdout.Result + $run.Stderr.Result
        $log | Set-Content -LiteralPath (Join-Path $run.Folder 'server.log')
        if ($ended) { return $log } else { return $null }
    } finally {
        if (-not $process.HasExited) { $process.Kill() }
        $process.Dispose()
    }
}

# Loads the helper, then the scene, on the server's own script engine; says so and stops the server when one of
# them does not load or the server is not hosting.
$load = 'js (function(){function stop(why){Log.err("__ROUND__ "+why);Core.app.exit();}' +
    'if(!Vars.state.isGame()||!Vars.net.server()){stop("the server is not hosting");return;}' +
    'var helper=Vars.mods.getScripts().runConsole(new Fi("drive.js").readString());' +
    'if(helper!="loaded"){stop("drive.js did not load: "+helper);return;}' +
    'var scene=Vars.mods.getScripts().runConsole(new Fi("scene.js").readString());' +
    'if(scene.indexOf("playing")!=0){stop("the scene did not load: "+scene);}})()'

# One scene on one jar: a fresh folder with the plugin, the map, the helper and the scene; the server started.
# A match server runs two folders below, because it reads the hub's files two levels up.
function Start-Scene($scene, [string]$jar, [string]$folder, [int]$port) {
    $matchServer = $scene.ContainsKey('Handshake')
    $serverFolder = if ($matchServer) { Join-Path $folder 'duel-workers/duel-1' } else { $folder }
    New-Item -ItemType Directory -Force "$folder/config", "$serverFolder/config/mods", "$serverFolder/config/maps" | Out-Null
    Copy-Item -LiteralPath $jar -Destination "$serverFolder/config/mods/EvictMapGenerator.jar"
    Copy-Item -LiteralPath $fixtureMap -Destination "$serverFolder/config/maps/integration.msav"
    # The next round stays on the fixture map.
    'duel.worker.map=integration' | Set-Content -LiteralPath "$serverFolder/config/evict-map-generator.properties"
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'drive.js') -Destination "$serverFolder/drive.js"
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot "scenes/$($scene.Name).js") -Destination "$serverFolder/scene.js"
    if ($matchServer) {
        ($scene.Handshake + @('label=Round proof') + $players + @('hub.ip=127.0.0.1', 'hub.port=6567')) |
            Set-Content -LiteralPath "$serverFolder/duel.properties"
    }
    $commands = @("config port $port", 'config roundExtraTime 3', 'oregen seed 42', 'host integration pvp', $load)
    $run = Start-Server $serverFolder $commands $matchServer
    $run.Transcript = Join-Path $serverFolder 'round.txt'
    return $run
}

# What is wrong with one side's run of a scene, as a list; empty when the scene ran to its end.
function Get-RunProblems($run, [string]$side) {
    $log = Wait-Server $run $sceneLimitSeconds
    # The copied plugin jar is as large as everything else a scene leaves behind; the transcript and log stay.
    Remove-Item -Recurse -Force -LiteralPath (Join-Path $run.Folder 'config/mods') -ErrorAction SilentlyContinue
    if ($null -eq $log) { return @("the server with the $side jar was still running after $sceneLimitSeconds seconds (see $($run.Folder)/server.log)") }
    if (-not (Test-Path $run.Transcript)) {
        # The loader says in the log why it stopped the server.
        $why = @($log -split "`r?`n" | Where-Object { $_ -match '__ROUND__ ' } | ForEach-Object { $_ -replace '^.*__ROUND__ ', '' }) | Select-Object -Last 1
        if (-not $why) { $why = 'the server ended before the scene was loaded' }
        return @("the scene did not start on the $side jar: $why (see $($run.Folder)/server.log)")
    }
    $lines = @(Get-Content -LiteralPath $run.Transcript)
    $problems = @()
    if ($lines.Count -eq 0 -or $lines[-1] -cne '__DONE__') {
        $problems += "the scene did not reach its end on the $side jar (see $($run.Transcript) and server.log beside it)"
    }
    # What the helper writes when a step's condition never came, a part or a field was not found, a step threw.
    foreach ($mark in @('^  TIMEOUT', 'not-found', '^  ERROR ')) {
        $hit = $lines | Where-Object { $_ -cmatch $mark } | Select-Object -First 1
        if ($hit) { $problems += "on the $side jar: $($hit.Trim())" }
    }
    return $problems
}

# Where two files part: the first line that differs, as each side has it.
function Get-FirstDifference([string]$oldFile, [string]$newFile) {
    $oldLines = @(Get-Content -LiteralPath $oldFile)
    $newLines = @(Get-Content -LiteralPath $newFile)
    $count = [Math]::Max($oldLines.Count, $newLines.Count)
    $step = ''
    for ($index = 0; $index -lt $count; $index++) {
        $oldLine = if ($index -lt $oldLines.Count) { $oldLines[$index] } else { '<no such line>' }
        $newLine = if ($index -lt $newLines.Count) { $newLines[$index] } else { '<no such line>' }
        if ($oldLine -cne $newLine) {
            return @("line $($index + 1), in $step", "  old: $oldLine", "  new: $newLine")
        }
        if ($oldLine -like '== *') { $step = $oldLine.Substring(3) }
    }
    return @('the same lines, other bytes (line ends or spaces)')
}

if (-not $New) { $New = Join-Path $repo 'build/libs/EvictMapGenerator.jar' }
if (-not (Test-Path $New)) { throw 'Build the plugin jar first.' }
$New = (Resolve-Path -LiteralPath $New).Path
if ($Old) {
    $oldNote = 'given with -Old'
} else {
    $Old = Get-JarOfCommit $OldCommit
    $oldNote = "built from commit $OldCommit"
}
if (-not (Test-Path $Old)) { throw "No old jar at $Old" }
$Old = (Resolve-Path -LiteralPath $Old).Path
$sceneFiles = @(Get-ChildItem (Join-Path $PSScriptRoot 'scenes') -Filter '*.js')
if ($sceneFiles.Count -ne $scenes.Count) { throw "Expected $($scenes.Count) scene files, found $($sceneFiles.Count)." }
New-Item -ItemType Directory -Force $cache | Out-Null
if (-not (Test-Path $server)) {
    Invoke-WebRequest -Uri "https://github.com/Anuken/Mindustry/releases/download/$version/server-release.jar" -OutFile $server
}

$javaVersion = (Get-Content -LiteralPath (Join-Path $jdk 'release') | Where-Object { $_ -like 'JAVA_VERSION=*' }) -replace '^JAVA_VERSION=', '' -replace '"', ''
Write-Host "Java $javaVersion ($jdk)"
Write-Host "Old jar: $Old ($oldNote; $(Get-JarNote $Old))"
Write-Host "New jar: $New ($(Get-JarNote $New))"

$testRoot = Join-Path $repo "build/round/$([guid]::NewGuid())"

# A plain 1024x1024 map with two cores, made without the plugin: something to host.
$fixture = Join-Path $testRoot 'fixture'
$makeMap = 'js (function(){Vars.world.loadGenerator(1024,1024,cons(function(t){t.fill();for(var i=0;i<1024*1024;i++){t.geti(i).setFloor(Blocks.stone);}t.get(400,400).setBlock(Blocks.coreShard,Team.sharded,0);t.get(600,600).setBlock(Blocks.coreShard,Team.crux,0);}));var tags=new StringMap();tags.put("name","integration");SaveIO.write(new Fi("config/maps/integration.msav"),tags);Log.info("__MAP_WRITTEN__");})()'
$fixtureLog = Wait-Server (Start-Server $fixture @("config port $firstPort", 'host Fork pvp', $makeMap, 'exit') $false) $sceneLimitSeconds
if ("$fixtureLog" -notmatch '__MAP_WRITTEN__') { throw "Could not make the fixture map (see $fixture/server.log)." }
$fixtureMap = Join-Path $fixture 'config/maps/integration.msav'

# The two jars play a scene side by side, each on its own port; nothing in a transcript depends on a clock.
$different = 0
$port = $firstPort
foreach ($scene in $scenes) {
    $oldRun = Start-Scene $scene $Old (Join-Path $testRoot "old/$($scene.Name)") (++$port)
    $newRun = Start-Scene $scene $New (Join-Path $testRoot "new/$($scene.Name)") (++$port)
    $problems = @(Get-RunProblems $oldRun 'old') + @(Get-RunProblems $newRun 'new')
    $details = @()
    $size = ''
    if ((Test-Path $oldRun.Transcript) -and (Test-Path $newRun.Transcript)) {
        $size = " ($(@(Get-Content -LiteralPath $oldRun.Transcript).Count) lines)"
        if ((Get-FileHash -LiteralPath $oldRun.Transcript).Hash -ne (Get-FileHash -LiteralPath $newRun.Transcript).Hash) {
            $problems += 'the transcripts differ'
            $details += 'round.txt, ' + ((Get-FirstDifference $oldRun.Transcript $newRun.Transcript) -join "`n             ")
        }
    }

    if ($problems.Count -eq 0) {
        Write-Host "  ok         $($scene.Name)$size"
    } else {
        $different++
        Write-Host "  DIFFERENT  $($scene.Name)$size - $($problems -join '; ')"
        foreach ($detail in $details) { Write-Host "             $detail" }
    }
}

Write-Host "Outputs: $testRoot"
if ($different -eq 0) {
    Write-Host "PASS: $($scenes.Count) scenes, both jars play the round alike"
    exit 0
}
Write-Host "FAIL: $different of $($scenes.Count) scenes differ or did not run"
exit 1
