# Opens the game with the mod at the title screen, to play freely. Worlds are kept in run\saves.
# Usage: tools\play.ps1      (build first; do not build while the game is open)
$root = Split-Path $PSScriptRoot -Parent
$java = Get-ChildItem "$env:USERPROFILE\.gradle\jdks" -Directory | ForEach-Object { Join-Path $_.FullName 'bin\javaw.exe' } | Where-Object { (Test-Path $_) -and $_ -match '-21-' } | Select-Object -First 1
$dev = "$root\build\moddev"
$modules = (Get-Content "$dev\clientRunVmArgs.txt")[1].Replace('\\', '\').Trim('"')
$gameJar = Get-ChildItem "$dev\artifacts" -Filter 'neoforge-*.jar' | Where-Object Name -notmatch 'sources|merged' | ForEach-Object FullName
$classpath = (@($gameJar) + @(Get-Content "$dev\clientLegacyClasspath.txt" | Where-Object { $_ }) + @($modules)) -join ';'
$folders = "$root\build\classes\java\main", "$root\build\resources\main", "$root\build\classes\java\gametest", "$root\build\resources\gametest"
$dir = "$root\run"
New-Item -ItemType Directory -Force $dir | Out-Null
if (-not (Test-Path "$dir\options.txt")) { [IO.File]::WriteAllText("$dir\options.txt", "onboardAccessibility:false`nrenderDistance:12`nsoundCategory_master:0.5`ntutorialStep:none`n") }
$env:MOD_CLASSES = ($folders | ForEach-Object { "veilrealms%%$_" }) -join ';'
$env:VEILREALMS_WATCH = $null; $env:VEILREALMS_GAME = $null; $env:VEILREALMS_FILM = $null
$process = Start-Process $java -WorkingDirectory $dir -PassThru -ArgumentList "-Xmx4G -cp `"$classpath`" `"@$dev\clientRunVmArgs.txt`" `"@$dev\clientRunProgramArgs.txt`" --width 1280 --height 720"
"started, process $($process.Id)"