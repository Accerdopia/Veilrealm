# Opens the game with the mod, in a new practice world, in front of a boss's altar. It stays open until you close it.
# Usage: tools\play-boss.ps1 5      0-4: moonlit bosses, 5 Icy Monkey, 6 Frozen Sorcerer, 7 Yeti, 8 Vech, 9 Jenivia,
#                                  10 Tornado Witch, 11 Ghastanious, 12 Dragoon, 13 Dark Angel, 14 Void, 15 Magician, 16 Shadow Shark, 17 Hydra, 18 Forsaken Knight, 19 Pandea (with -Watch: a gentle bot that cannot die, skill names on screen)
#        tools\play-boss.ps1 5 -Watch      a bot fights the boss three times while you watch, then the game closes
#        tools\play-boss.ps1 '10,11,12,13' -Watch      one whole fight after the other
#        tools\play-boss.ps1 '14,15,19' -Watch -Game   only the mini-games of Void, the Magician and Pandea, without the fight before them
param([string]$Boss = '5', [switch]$Watch, [switch]$Game)
$root = Split-Path $PSScriptRoot -Parent
$java = Get-ChildItem "$env:USERPROFILE\.gradle\jdks" -Directory | ForEach-Object { Join-Path $_.FullName 'bin\javaw.exe' } | Where-Object { (Test-Path $_) -and $_ -match '-21-' } | Select-Object -First 1
$dev = "$root\build\moddev"
$modules = (Get-Content "$dev\clientRunVmArgs.txt")[1].Replace('\\', '\').Trim('"')
$gameJar = Get-ChildItem "$dev\artifacts" -Filter 'neoforge-*.jar' | Where-Object Name -notmatch 'sources|merged' | ForEach-Object FullName
$classpath = (@($gameJar) + @(Get-Content "$dev\clientLegacyClasspath.txt" | Where-Object { $_ }) + @($modules)) -join ';'
$folders = "$root\build\classes\java\main", "$root\build\resources\main", "$root\build\classes\java\gametest", "$root\build\resources\gametest"
$dir = "$root\build\clients\play"
New-Item -ItemType Directory -Force $dir | Out-Null
foreach ($old in 'saves\shots', 'ready.png') { if (Test-Path "$dir\$old") { Remove-Item "$dir\$old" -Recurse -Force } } # the last practice world
if (-not (Test-Path "$dir\options.txt")) { [IO.File]::WriteAllText("$dir\options.txt", "onboardAccessibility:false`nrenderDistance:10`nsoundCategory_master:0.5`ntutorialStep:none`n") }
$what = if ($Watch) { "-Dveilrealms.fights=$(if ($Boss -match ',') { $Boss } else { "$Boss,$Boss,$Boss" })" } else { "-Dveilrealms.play=$Boss" }
$env:MOD_CLASSES = ($folders | ForEach-Object { "veilrealms%%$_" }) -join ';'
$env:VEILREALMS_WATCH = if ($Watch) { '1' } else { $null }
$env:VEILREALMS_GAME = if ($Game) { '1' } else { $null }
$process = Start-Process $java -WorkingDirectory $dir -PassThru -ArgumentList "-Xmx4G $what -cp `"$classpath`" `"@$dev\clientRunVmArgs.txt`" `"@$dev\clientRunProgramArgs.txt`" --width 1280 --height 720"
"started, process $($process.Id)"