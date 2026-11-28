# Drives two jars of the plugin through the same script on the same prepared player databases and compares,
# byte for byte, everything that comes out: the tables after every step, every answer, the log lines, and the
# file as it lies on disk after the process has ended.
# Prints one line per case and ends with PASS or FAIL; exit code 1 when a case differs.
#
#   pwsh tests/data-file/compare.ps1                        old jar: built from the commit before step 4c
#   pwsh tests/data-file/compare.ps1 -OldCommit <commit>    old jar: built from that commit
#   pwsh tests/data-file/compare.ps1 -Old <jar> -New <jar>  two jars that are already built
#
# The new jar is build/libs/EvictMapGenerator.jar unless given. An old jar built here is kept in
# build/data-file/before-<commit>/ and used again on the next run. Java is $env:JAVA_HOME, else VSCode's.
param(
    [string]$OldCommit = '99512803d97992e835c34501803d16a6d1a2fce2',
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

$cases = @('missing', 'legacy', 'repair', 'current')
$outputs = @('steps.txt', 'answers.txt', 'log.txt', 'final.txt')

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
    $folder = Join-Path $repo "build/data-file/before-$hash"
    $jar = Join-Path $folder 'build/libs/EvictMapGenerator.jar'
    if (Test-Path $jar) { return $jar }

    Write-Host "Building the old jar from commit $hash (once; kept in build/data-file/before-$hash) ..."
    New-Item -ItemType Directory -Force $folder | Out-Null
    $archive = Join-Path $repo "build/data-file/before-$hash.zip"
    & git -C $repo archive --format=zip -o $archive $hash
    if ($LASTEXITCODE -ne 0) { throw "Could not read the source of commit $hash." }
    Expand-Archive -LiteralPath $archive -DestinationPath $folder -Force
    Remove-Item -LiteralPath $archive
    $log = Join-Path $repo "build/data-file/before-$hash.build.log"
    $code = Invoke-Program (Join-Path $folder 'gradlew.bat') @('jar', '--console=plain', '-q') $folder $log
    if ($code -ne 0 -or -not (Test-Path $jar)) { throw "The old jar did not build - see $log" }
    return $jar
}

function Get-JarNote([string]$jar) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
    try {
        if ($zip.Entries | Where-Object { $_.FullName -eq 'Extinction/players/PlayerDataManager.class' }) {
            return 'has PlayerDataManager'
        }
        return 'has no PlayerDataManager'
    } finally {
        $zip.Dispose()
    }
}

# One case on one jar: a fresh folder, the script run there, then the second run that reads the file the first
# one left when it ended. Returns the first exit code that is not 0, else 0.
function Invoke-Drive([string]$jar, [string]$folder, [string]$case) {
    New-Item -ItemType Directory -Force $folder | Out-Null
    $drive = Join-Path $PSScriptRoot 'Drive.java'
    $code = Invoke-Program "$jdk/bin/java.exe" @('-cp', "$jar;$dependency", $drive, $case, (Join-Path $PSScriptRoot 'cases')) $folder "$folder/drive.log"
    if ($code -ne 0) { return $code }
    return Invoke-Program "$jdk/bin/java.exe" @('-cp', "$jar;$dependency", $drive, '--dump') $folder "$folder/dump.log"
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
$caseFiles = @(Get-ChildItem (Join-Path $PSScriptRoot 'cases') -Filter '*.sql')
if ($caseFiles.Count -ne $cases.Count - 1) { throw "Expected $($cases.Count - 1) case files, found $($caseFiles.Count)." }

$javaVersion = (Get-Content -LiteralPath (Join-Path $jdk 'release') | Where-Object { $_ -like 'JAVA_VERSION=*' }) -replace '^JAVA_VERSION=', '' -replace '"', ''
Write-Host "Java $javaVersion ($jdk)"
Write-Host "Old jar: $Old ($oldNote; $(Get-JarNote $Old))"
Write-Host "New jar: $New ($(Get-JarNote $New))"

$testRoot = Join-Path $repo "build/data-file/$([guid]::NewGuid())"
$different = 0
foreach ($case in $cases) {
    $oldFolder = Join-Path $testRoot "old/$case"
    $newFolder = Join-Path $testRoot "new/$case"
    $oldCode = Invoke-Drive $Old $oldFolder $case
    $newCode = Invoke-Drive $New $newFolder $case

    $problems = @()
    $details = @()
    if ($oldCode -ne 0) { $problems += "the script failed on the old jar (see $oldFolder/drive.log, dump.log)" }
    if ($newCode -ne 0) { $problems += "the script failed on the new jar (see $newFolder/drive.log, dump.log)" }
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
    Write-Host "PASS: $($cases.Count) cases, both jars keep the player database alike"
    exit 0
}
Write-Host "FAIL: $different of $($cases.Count) cases differ"
exit 1
