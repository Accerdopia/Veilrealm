# Builds the mod, then runs the in-game tests on twelve headless dev servers at the same time.
# Usage: powershell -File tools\run-tests.ps1
param([int]$TimeoutSeconds = 90, [switch]$SkipBuild, [string]$Repeat, [switch]$Quiet, [string]$Only, [string]$Weather)
# -Only crypt,world: just those groups
# -Weather rain: normally it never rains in the tests, because rain puts out the fire that some of them wait for
# -Quiet: while somebody plays on this computer. Two servers at a time, lowest priority, four processor threads.
$root = Split-Path $PSScriptRoot -Parent
$utf8 = New-Object Text.UTF8Encoding($false)
[Console]::InputEncoding = $utf8 # a new process inherits this for its stdin; the default adds a byte order mark
$groups = [ordered]@{
    crypt  = @('crypts', 'finalbosslocked', 'voidskills', 'loadout', 'accessories', 'vechskills', 'frozenorder', 'skywind')
    world  = @('terrain', 'portalroundtrip', 'lairden', 'ores', 'crafting', 'frozenterrain', 'monkeyskills')
    combat = @('magic', 'bossfight', 'recipesandloot', 'gear', 'spells', 'lairsilk', 'bossparty', 'frozenruins', 'yetiskills', 'icyscythe', 'kingmoonfall')
    bosses = @('bossmoonfang', 'bossmatron', 'pandeaskills', 'lairhalls', 'frozenmobs', 'jeniviawarmth', 'skyterrain', 'lairrift')
    mages  = @('bosscolossus', 'bossseer', 'jeniviaskills', 'laircastle', 'skyportal', 'babydragons', 'fungalmobs')
    frost  = @('sorcererskills', 'laircanopy', 'lairhollow', 'skyruins', 'exilechains', 'exileheave', 'jeniviapace')
    ice    = @('lairsanctum', 'lairgraves', 'skymobs', 'skyorder', 'infernodagger', 'frozenportal')
    halls  = @('laircathedral', 'arenashrines', 'exilerescue', 'fungalterrain')
    storm  = @('witchskills', 'ghasttrials', 'laircoven', 'lairroost', 'fungalportal', 'fungalspore')
    fallen = @('lairkeep', 'ghastskills', 'dragoonskills', 'arenaedge', 'fungalruins')
    angel  = @('angelskills', 'angelsanctuaries', 'roostcrystals', 'laircrater')
    lords  = @('pandeamasquerade', 'voidstarfall', 'laircrown', 'pandeavigil', 'pandeavigilplayed')
    forts  = @('wardsandkeepers', 'guardsfrozen')
    posts  = @('guardssky', 'veilmap')
    camps  = @('guardsfungal')
    stage  = @('magicianskills', 'curtaincall', 'sharkskills', 'lairtheatre', 'lairmire', 'laircitadel', 'forsakenskills', 'lairserpent', 'hydraskills', 'hydraheads', 'fungalorder', 'finalsharder', 'lairsapart', 'swordsgrow', 'encyclopedia')
    finals = @('finalsequal')
    relics = @('relicpowers', 'relicedges', 'relicmagic', 'relicstrength', 'relicarmor', 'armortexts', 'koreantexts', 'bosstrophies')
    rites  = @('masteryrise', 'masteryxp', 'masteryforms', 'questchain', 'blows', 'masterytexts', 'spellshow', 'elderthorn', 'cinderhorn', 'starless')
    semis  = @('lanternkeeper', 'rimeclaw', 'skylash', 'sporemother', 'groundoverworld')
    sites  = @('groundnether', 'groundend', 'groundmoonlit', 'groundfrozen', 'groundsky', 'groundfungal')
    helps  = @('questgoals', 'questrescue', 'questsiege', 'questpeace', 'questtexts', 'campoverworld')
    rests  = @('campnether', 'campend', 'campmoonlit', 'campfrozen', 'campsky', 'campfungal')
    astra  = @('astrawon', 'astrafalse', 'velgria')
    astral = @('astralost', 'ravenna')
    coven  = @('astraskills', 'coven', 'astraall')
    pillar = @('astrasystems', 'astrareality', 'elysara', 'seraphine')
    beasts = @('beasttaming', 'beastgifts', 'beasthelp', 'beastwhistle')
    drakes = @('dragoneggs', 'dragonbreath', 'dragonflight', 'dragonfruit')
    nests  = @('beasthomes')
    nestsfar = @('beasthomesfar')
    wild   = @('groundwild', 'campwild', 'beasthomeswild') # an ordinary overworld, not a flat one
}
# only when asked for with -Only measure: how much damage every boss does
if ('measure' -in ($Only -split ',')) { $groups['measure'] = @('bossdamage') }
if ($Only) { foreach ($k in @($groups.Keys)) { if ($k -notin ($Only -split ',')) { $groups.Remove($k) } } }
# -Repeat name,name: runs those tests on all servers, to see whether they depend on luck
if ($Repeat) { foreach ($k in @($groups.Keys)) { $groups[$k] = @($Repeat -split ',') } }

if (-not $env:JAVA_HOME) { $env:JAVA_HOME = (Get-ChildItem "$env:USERPROFILE\.jdks" -Directory | Where-Object Name -like 'jdk-17*' | Select-Object -First 1).FullName }
# use -SkipBuild when capturing the output: a new Gradle daemon would keep the pipe open
if (-not $SkipBuild) {
    & "$root\gradlew.bat" -p $root prepareServerRun gametestClasses classes --console=plain -q
    if ($LASTEXITCODE -ne 0) { Write-Output 'BUILD FAILED'; exit 1 }
}

$java = Get-ChildItem "$env:USERPROFILE\.gradle\jdks" -Directory | ForEach-Object { Join-Path $_.FullName 'bin\java.exe' } | Where-Object { (Test-Path $_) -and $_ -match '-21-' } | Select-Object -First 1
$modules = (Get-Content "$root\build\moddev\serverRunVmArgs.txt")[1].Replace('\\', '\').Trim('"')
$game = Get-ChildItem "$root\build\moddev\artifacts" -Filter 'neoforge-*.jar' | Where-Object Name -notmatch 'sources|merged' | ForEach-Object FullName
$classpath = (@($game) + @(Get-Content "$root\build\moddev\serverLegacyClasspath.txt" | Where-Object { $_ }) + @($modules)) -join ';'
$folders = "$root\build\classes\java\main", "$root\build\resources\main", "$root\build\classes\java\gametest", "$root\build\resources\gametest"
$started = Get-Date
$servers = @()
$port = 25600

function Start-Server($name, $port) {
    $dir = "$root\build\test-servers\$name"
    New-Item -ItemType Directory -Force $dir | Out-Null
    foreach ($old in 'world', 'logs') { if (Test-Path "$dir\$old") { Remove-Item "$dir\$old" -Recurse -Force } }
    [IO.File]::WriteAllText("$dir\server.properties", "server-ip=127.0.0.1`nserver-port=$port`nonline-mode=false`nlevel-type=minecraft\:$(if ($name -eq 'wild') { 'normal' } else { 'flat' })`nlevel-seed=20261228`nmax-tick-time=-1`nspawn-protection=0`nsync-chunk-writes=false`n", $utf8)
    $info = New-Object Diagnostics.ProcessStartInfo
    $info.FileName = $java
    $info.Arguments = "-Xmx2G -cp `"$classpath`" `"@$root\build\moddev\serverRunVmArgs.txt`" `"@$root\build\moddev\serverRunProgramArgs.txt`""
    $info.WorkingDirectory = $dir
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardInput = $true
    $info.RedirectStandardOutput = $true # everything is in logs\latest.log as well
    $info.EnvironmentVariables['MOD_CLASSES'] = ($folders | ForEach-Object { "veilrealms%%$_" }) -join ';'
    $process = [Diagnostics.Process]::Start($info)
    if ($Quiet) { $process.PriorityClass = 'Idle'; $process.ProcessorAffinity = [IntPtr](15 -shl ([Environment]::ProcessorCount - 4)) }
    $process.BeginOutputReadLine()
    [pscustomobject]@{ Name = $name; Log = "$dir\logs\latest.log"; Process = $process; Next = 0; Tests = $groups[$name]; Done = $false }
}

# raw bytes: the StreamWriter would put a byte order mark in front of the first command
function Send-Command($process, $text) {
    $bytes = [Text.Encoding]::ASCII.GetBytes("$text`n")
    $process.StandardInput.BaseStream.Write($bytes, 0, $bytes.Length)
    $process.StandardInput.BaseStream.Flush()
}

function Read-Log($file) {
    if (-not (Test-Path $file)) { return '' }
    $stream = [IO.File]::Open($file, 'Open', 'Read', 'ReadWrite')
    try { (New-Object IO.StreamReader($stream)).ReadToEnd() } finally { $stream.Dispose() }
}

try {
    $waiting = [Collections.Queue]@($groups.Keys)
    while (($waiting.Count -or ($servers | Where-Object { -not $_.Done })) -and ((Get-Date) - $started).TotalSeconds -lt $TimeoutSeconds) {
        while ($waiting.Count -and (-not $Quiet -or @($servers | Where-Object { -not $_.Process.HasExited }).Count -lt 2)) { $port++; $servers += Start-Server $waiting.Dequeue() $port }
        Start-Sleep -Milliseconds $(if ($Quiet) { 1500 } else { 500 })
        foreach ($s in $servers | Where-Object { -not $_.Done }) {
            if ($s.Process.HasExited) { $s.Done = $true; continue }
            $text = Read-Log $s.Log
            if ($text -notmatch 'Done \(') { continue }
            if ($text -match 'Error executing task on Chunk source') { Send-Command $s.Process 'stop'; $s.Done = $true; continue } # the world is broken: that test would never end
            # tests run one after another: start the next when the previous has reported
            $finished = [regex]::Matches($text, '\[VR\] PASS| failed at ').Count
            if ($text -match 'Unknown or incomplete command|Incorrect argument|No such test') { Send-Command $s.Process 'stop'; $s.Done = $true; continue }
            if ($finished -lt $s.Next) { continue }
            if ($s.Next -eq 0) {
                Send-Command $s.Process 'gamerule doWeatherCycle false'
                if ($Weather) { Send-Command $s.Process "weather $Weather" }
                Send-Command $s.Process 'tick sprint 100000000'
            }
            if ($s.Next -lt $s.Tests.Count) { Send-Command $s.Process "test run $($s.Tests[$s.Next])"; $s.Next++ }
            else { Send-Command $s.Process 'stop'; $s.Done = $true }
        }
    }
} finally {
    foreach ($s in $servers) {
        if (-not $s.Process.HasExited) { try { Send-Command $s.Process 'stop' } catch {} }
        if (-not $s.Process.WaitForExit(20000)) { $s.Process.Kill() }
    }
}

$bad = $groups.Count - $servers.Count # those that never got their turn
if ($bad) { Write-Output "NOT RUN for lack of time: $bad groups" }
foreach ($s in $servers) {
    $text = Read-Log $s.Log
    $passed = [regex]::Matches($text, '\[VR\] PASS').Count
    if ($passed -lt $s.Tests.Count) { $bad++ }
    Write-Output "=== $($s.Name): $passed of $($s.Tests.Count) passed"
    $text -split "`r?`n" | Where-Object { $_ -match '\[VR\]|/ERROR|/FATAL|failed|Exception|Unknown|Incorrect|No such test|passed' } | Select-Object -First 25 | ForEach-Object { '  ' + $_.Substring(0, [Math]::Min(400, $_.Length)) }
}
Write-Output ("finished in {0:n0}s" -f ((Get-Date) - $started).TotalSeconds)
exit $bad
