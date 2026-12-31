# One MP4 out of one or more folders of pictures named after their millisecond (see run-clients.ps1 -Astra with VEILREALMS_FILM).
# The pictures of a second folder must start near 0 ms, or the video stands still for that long.
# Usage: tools\make-video.ps1 out.mp4 folder,folder [-Megabits 8]
param([string]$Out, [string[]]$Folders, [int]$Megabits = 8, [string]$Look, [int[]]$Seconds)
$exe = "$PSScriptRoot\..\build\MakeVideo.exe"; $source = "$PSScriptRoot\MakeVideo.cs"
if (-not (Test-Path $exe) -or (Get-Item $source).LastWriteTime -gt (Get-Item $exe).LastWriteTime) {
    $fw = "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319"; $md = "$env:WINDIR\System32\WinMetadata"; $gac = "$env:WINDIR\Microsoft.NET\assembly\GAC_MSIL"
    $refs = foreach ($n in 'System.Runtime', 'System.Runtime.InteropServices.WindowsRuntime', 'System.Threading.Tasks') { "/r:$((Get-ChildItem "$gac\$n\*\$n.dll" | Select-Object -First 1).FullName)" }
    & "$fw\csc.exe" /nologo /platform:x64 /optimize "/out:$exe" /r:System.Drawing.dll @refs "/r:$fw\System.Runtime.WindowsRuntime.dll" "/r:$md\Windows.Foundation.winmd" "/r:$md\Windows.Media.winmd" "/r:$md\Windows.Storage.winmd" "/r:$md\Windows.Graphics.winmd" "/r:$md\Windows.UI.winmd" $source
    if ($LASTEXITCODE) { exit 1 }
}
if ($Look) { & $exe --look $Out $Look @Seconds } else { & $exe $Out $Megabits @Folders }