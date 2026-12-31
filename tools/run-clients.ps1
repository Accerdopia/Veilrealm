# Starts dev clients side by side and waits for them. The project must be built (gradlew classes gametestClasses prepareClientRun).
# Usage: tools\run-clients.ps1 -Shots '^1[12]','^1[34]' -Fights '0,1','2,3'
param([string[]]$Shots = @(), [string[]]$Fights = @(), [string[]]$Astra = @(), [int]$TimeoutSeconds = 150, [string]$Language = 'en_us')
$root = Split-Path $PSScriptRoot -Parent
$java = Get-ChildItem "$env:USERPROFILE\.gradle\jdks" -Directory | ForEach-Object { Join-Path $_.FullName 'bin\java.exe' } | Where-Object { (Test-Path $_) -and $_ -match '-21-' } | Select-Object -First 1
$dev = "$root\build\moddev"
$modules = (Get-Content "$dev\clientRunVmArgs.txt")[1].Replace('\\', '\').Trim('"')
$game = Get-ChildItem "$dev\artifacts" -Filter 'neoforge-*.jar' | Where-Object Name -notmatch 'sources|merged' | ForEach-Object FullName
$classpath = (@($game) + @(Get-Content "$dev\clientLegacyClasspath.txt" | Where-Object { $_ }) + @($modules)) -join ';'
$folders = "$root\build\classes\java\main", "$root\build\resources\main", "$root\build\classes\java\gametest", "$root\build\resources\gametest"
$runs = @()
foreach ($s in $Shots) { $runs += ,@("shots$($runs.Count)", "-Dveilrealms.shots=$s") }
foreach ($f in $Fights) { $runs += ,@("fights$($runs.Count)", "-Dveilrealms.fights=$f") }
# -Astra astra,coven: a bot against Astra or against the Four Witches; with VEILREALMS_FILM every moment is saved
foreach ($a in $Astra) { $runs += ,@("film_$a", "-Dveilrealms.astra=$a") }
$clients = @()
foreach ($run in $runs) {
    $dir = "$root\build\clients\$($run[0])"
    New-Item -ItemType Directory -Force $dir | Out-Null
    foreach ($old in 'saves', 'out', 'logs') { if (Test-Path "$dir\$old") { Remove-Item "$dir\$old" -Recurse -Force } }
    [IO.File]::WriteAllText("$dir\options.txt", "onboardAccessibility:false`npauseOnLostFocus:false`nrenderDistance:10`nsoundCategory_master:0.0`ntutorialStep:none`nlang:$Language`n")
    $info = New-Object Diagnostics.ProcessStartInfo
    $info.FileName = $java
    $info.Arguments = "-Xmx3G $($run[1]) -cp `"$classpath`" `"@$dev\clientRunVmArgs.txt`" `"@$dev\clientRunProgramArgs.txt`" --width 1280 --height 720"
    $info.WorkingDirectory = $dir
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardInput = $true
    $info.RedirectStandardError = $true
    $info.RedirectStandardOutput = $true # everything is in logs\latest.log as well
    $info.EnvironmentVariables['MOD_CLASSES'] = ($folders | ForEach-Object { "veilrealms%%$_" }) -join ';'
    $process = [Diagnostics.Process]::Start($info)
    $process.BeginOutputReadLine()
    $errors = $process.StandardError.ReadToEndAsync()
    $clients += [pscustomobject]@{ Dir = $dir; Process = $process; Errors = $errors }
}
$end = (Get-Date).AddSeconds($TimeoutSeconds)
try {
foreach ($c in $clients) {
    $left = [Math]::Max(1, [int]($end - (Get-Date)).TotalMilliseconds)
    if (-not $c.Process.WaitForExit($left)) { $c.Process.Kill(); Write-Output "$($c.Dir): stopped after $TimeoutSeconds s" }
    Write-Output "$(Split-Path $c.Dir -Leaf): exit $($c.Process.ExitCode), $(@(Get-ChildItem "$($c.Dir)\out" -Recurse -Filter *.png -ErrorAction SilentlyContinue).Count) pictures"
    if ($c.Process.ExitCode) { $c.Errors.Result.Split("`n") | Select-Object -First 8 }
    if (Test-Path "$($c.Dir)\logs\latest.log") { Select-String -Path "$($c.Dir)\logs\latest.log" -Pattern '\[VR\]|/ERROR|/FATAL|Missing texture|Exception' | Select-Object -First 12 | ForEach-Object { '  ' + $_.Line.Substring(0, [Math]::Min(300, $_.Line.Length)) } }
}
} finally {
    # also when the caller stops listening early: no client of this run stays open
    foreach ($c in $clients) { if (-not $c.Process.HasExited) { $c.Process.Kill() } }
}
