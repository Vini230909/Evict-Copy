# Feeds the same settings files to two jars of the plugin and compares, byte for byte, everything that comes out:
# the values in memory, the log lines, and the settings file after start-up and after each kind of write.
# Prints one line per case and ends with PASS or FAIL; exit code 1 when a case differs.
#
#   pwsh tests/config-file/compare.ps1                        old jar: built from the commit before step 4b
#   pwsh tests/config-file/compare.ps1 -OldCommit <commit>    old jar: built from that commit
#   pwsh tests/config-file/compare.ps1 -Old <jar> -New <jar>  two jars that are already built
#
# The new jar is build/libs/EvictMapGenerator.jar unless given. An old jar built here is kept in
# build/config-file/before-<commit>/ and used again on the next run. Java is $env:JAVA_HOME, else VSCode's.
param(
    [string]$OldCommit = 'ae327f1c3727a7feda10c163d81f50f89b3c2ac6',
    [string]$Old = '',
    [string]$New = ''
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$jdk = $env:JAVA_HOME
if (-not $jdk) {
    $jdk = (Get-ChildItem "$env:USERPROFILE/.vscode/extensions/redhat.java-*/jre/*" | Select-Object -First 1).FullName
}
$gradleCache = $env:GRADLE_USER_HOME
if (-not $gradleCache) { $gradleCache = "$env:USERPROFILE/.gradle" }
$dependency = (Get-ChildItem "$gradleCache/caches/modules-2/files-2.1/Anuken/Mindustry/v157.4" -Recurse -Filter '*.jar' | Select-Object -First 1).FullName

$cases = @('missing', 'defaults', 'all-set', 'old-keys', 'old-and-new', 'bad-ore', 'bad-wall-sum', 'bad-comma',
    'bad-old-key', 'bad-first-half', 'match-server')
$outputs = @('1-start.properties', 'values.txt', '2-save.properties', '3-strict.properties', '4-hub.properties',
    '5-port.properties', '6-port-off.properties', '7-off.properties', 'log.txt')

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
    $folder = Join-Path $repo "build/config-file/before-$hash"
    $jar = Join-Path $folder 'build/libs/EvictMapGenerator.jar'
    if (Test-Path $jar) { return $jar }

    Write-Host "Building the old jar from commit $hash (once; kept in build/config-file/before-$hash) ..."
    New-Item -ItemType Directory -Force $folder | Out-Null
    $archive = Join-Path $repo "build/config-file/before-$hash.zip"
    & git -C $repo archive --format=zip -o $archive $hash
    if ($LASTEXITCODE -ne 0) { throw "Could not read the source of commit $hash." }
    Expand-Archive -LiteralPath $archive -DestinationPath $folder -Force
    Remove-Item -LiteralPath $archive
    $log = Join-Path $repo "build/config-file/before-$hash.build.log"
    $code = Invoke-Program (Join-Path $folder 'gradlew.bat') @('jar', '--console=plain', '-q') $folder $log
    if ($code -ne 0 -or -not (Test-Path $jar)) { throw "The old jar did not build - see $log" }
    return $jar
}

function Test-HasOldSettings([string]$jar) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
    try {
        return [bool]($zip.Entries | Where-Object { $_.FullName -eq 'Extinction/map/EvictSettings.class' })
    } finally {
        $zip.Dispose()
    }
}

function Get-JarNote([string]$jar) {
    if (Test-HasOldSettings $jar) { return 'has EvictSettings' } else { return 'has no EvictSettings' }
}

# One case on one jar: a fresh folder, the case's file in its config/, the probe run there.
function Invoke-Probe([string]$jar, [string]$folder, [string]$case) {
    New-Item -ItemType Directory -Force $folder | Out-Null
    if ($case -ne 'missing') {
        New-Item -ItemType Directory -Force "$folder/config" | Out-Null
        Copy-Item -LiteralPath (Join-Path $PSScriptRoot "cases/$case.properties") -Destination "$folder/config/evict-map-generator.properties"
    }
    return Invoke-Program "$jdk/bin/java.exe" @('-cp', "$jar;$dependency", (Join-Path $PSScriptRoot 'Probe.java')) $folder "$folder/probe.log"
}

# Where two files part: the first line that differs, as each side has it.
function Get-FirstDifference([string]$oldFile, [string]$newFile) {
    $oldLines = @(Get-Content -LiteralPath $oldFile)
    $newLines = @(Get-Content -LiteralPath $newFile)
    $count = [Math]::Max($oldLines.Count, $newLines.Count)
    for ($index = 0; $index -lt $count; $index++) {
        $oldLine = if ($index -lt $oldLines.Count) { $oldLines[$index] } else { '<no such line>' }
        $newLine = if ($index -lt $newLines.Count) { $newLines[$index] } else { '<no such line>' }
        if ($oldLine -cne $newLine) {
            return @("line $($index + 1)", "  old: $oldLine", "  new: $newLine")
        }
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
$caseFiles = @(Get-ChildItem (Join-Path $PSScriptRoot 'cases') -Filter '*.properties')
if ($caseFiles.Count -ne $cases.Count - 1) { throw "Expected $($cases.Count - 1) case files, found $($caseFiles.Count)." }

$javaVersion = (Get-Content -LiteralPath (Join-Path $jdk 'release') | Where-Object { $_ -like 'JAVA_VERSION=*' }) -replace '^JAVA_VERSION=', '' -replace '"', ''
Write-Host "Java $javaVersion ($jdk)"
Write-Host "Old jar: $Old ($oldNote; $(Get-JarNote $Old))"
Write-Host "New jar: $New ($(Get-JarNote $New))"

$testRoot = Join-Path $repo "build/config-file/$([guid]::NewGuid())"
$different = 0
foreach ($case in $cases) {
    $oldFolder = Join-Path $testRoot "old/$case"
    $newFolder = Join-Path $testRoot "new/$case"
    $oldCode = Invoke-Probe $Old $oldFolder $case
    $newCode = Invoke-Probe $New $newFolder $case

    $problems = @()
    $details = @()
    if ($oldCode -ne 0) { $problems += "the probe failed on the old jar (see $oldFolder/probe.log)" }
    if ($newCode -ne 0) { $problems += "the probe failed on the new jar (see $newFolder/probe.log)" }
    foreach ($name in $outputs) {
        $oldFile = Join-Path $oldFolder $name
        $newFile = Join-Path $newFolder $name
        if (-not (Test-Path $oldFile) -or -not (Test-Path $newFile)) {
            $problems += "$name was not written"
            continue
        }
        if ((Get-FileHash -LiteralPath $oldFile).Hash -ne (Get-FileHash -LiteralPath $newFile).Hash) {
            $problems += $name
            $details += "$name, " + ((Get-FirstDifference $oldFile $newFile) -join "`n             ")
        }
    }

    if ($problems.Count -eq 0) {
        Write-Host "  ok         $case"
    } else {
        $different++
        Write-Host "  DIFFERENT  $case - $($problems -join '; ')"
        foreach ($detail in $details) { Write-Host "             $detail" }
    }
}

Write-Host "Outputs: $testRoot"
if ($different -eq 0) {
    Write-Host "PASS: $($cases.Count) cases, both jars read and write the settings file alike"
    exit 0
}
Write-Host "FAIL: $different of $($cases.Count) cases differ"
exit 1
