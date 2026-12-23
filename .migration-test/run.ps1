$ErrorActionPreference='Continue'
$dir="$env:LOCALAPPDATA\Programs\epic-launcher"
function Links { foreach($d in @([Environment]::GetFolderPath('Desktop'),"$env:APPDATA\Microsoft\Windows\Start Menu\Programs","$env:APPDATA\Microsoft\Internet Explorer\Quick Launch\User Pinned\TaskBar")){ Get-ChildItem $d -Filter 'Epic*.lnk' -EA SilentlyContinue | % { $t=(New-Object -ComObject WScript.Shell).CreateShortcut($_.FullName).TargetPath; "LINK $($_.FullName) -> $t exists=$(Test-Path $t)" } } }
function Uninst { Get-ItemProperty HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\* | ? { $_.DisplayName -like 'Epic*' } | % { "UNINSTALL $($_.DisplayName) $($_.DisplayVersion) $($_.InstallLocation)" } }
Invoke-WebRequest https://github.com/EpicLegendOP-1/EpicLauncher/releases/download/v1.4.0/Epic-Launcher-Setup-1.4.0.exe -OutFile old.exe
Start-Process .\old.exe -ArgumentList '/S' -Wait; Start-Sleep 3
$pin="$env:APPDATA\Microsoft\Internet Explorer\Quick Launch\User Pinned\TaskBar"; New-Item -Force -ItemType Directory $pin | Out-Null
Copy-Item "$env:APPDATA\Microsoft\Windows\Start Menu\Programs\Epic Launcher.lnk" $pin
"== BEFORE"; (Get-ChildItem $dir -Filter *.exe).Name; Links; Uninst
Start-Process "$dir\Epic Launcher.exe" -ArgumentList '--inspect=9229'
node .migration-test/drive.js 9229 seed
"== UPDATE (old app still open, same arguments as the in-app updater)"
$new=(Get-ChildItem dist\Epic-Client-Setup-*.exe)[0].FullName
$p=Start-Process $new -ArgumentList '--updated','--force-run' -PassThru
if(-not $p.WaitForExit(240000)){ 'INSTALLER HUNG' }; Start-Sleep 12
"installer exit $($p.ExitCode)"
"== AFTER"; (Get-ChildItem $dir -Filter *.exe).Name; Links; Uninst
"RUNNING: " + ((Get-Process 'Epic*' -EA SilentlyContinue | Select -Expand Name | Sort -Unique) -join ', ')
Get-Process 'Epic*' -EA SilentlyContinue | Stop-Process -Force; Start-Sleep 2
Start-Process "$dir\Epic Client.exe" -ArgumentList '--inspect=9230'
node .migration-test/drive.js 9230 check
