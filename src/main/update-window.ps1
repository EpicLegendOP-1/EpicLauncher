param([string]$Installer, [string]$App, [string]$Version, [string]$Logo, [int]$LauncherPid = 0)
# Epic Launcher update window: runs the installer silently, shows progress, then reopens the launcher.
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
[System.Windows.Forms.Application]::EnableVisualStyles()

$bg = [System.Drawing.Color]::FromArgb(14, 11, 32)
$accent = [System.Drawing.Color]::FromArgb(139, 92, 246)

$f = New-Object System.Windows.Forms.Form
$f.Text = 'Updating Epic Launcher'
$f.FormBorderStyle = 'None'
$f.StartPosition = 'CenterScreen'
$f.Size = New-Object System.Drawing.Size(460, 260)
$f.BackColor = $bg
$f.TopMost = $true
$f.ShowInTaskbar = $true

if ($Logo -and (Test-Path $Logo)) {
  $pic = New-Object System.Windows.Forms.PictureBox
  $pic.SizeMode = 'Zoom'
  $pic.Size = New-Object System.Drawing.Size(76, 76)
  $pic.Location = New-Object System.Drawing.Point(192, 22)
  try { $pic.Image = [System.Drawing.Image]::FromFile($Logo) } catch {}
  $f.Controls.Add($pic)
}

function New-Label($text, $y, $size, $bold, $color) {
  $l = New-Object System.Windows.Forms.Label
  $l.Text = $text
  $l.ForeColor = $color
  $style = if ($bold) { [System.Drawing.FontStyle]::Bold } else { [System.Drawing.FontStyle]::Regular }
  $l.Font = New-Object System.Drawing.Font('Segoe UI', $size, $style)
  $l.TextAlign = 'MiddleCenter'
  $l.Size = New-Object System.Drawing.Size(460, 30)
  $l.Location = New-Object System.Drawing.Point(0, $y)
  $f.Controls.Add($l)
  return $l
}

$title = New-Label "Updating Epic Launcher to $Version" 108 14 $true ([System.Drawing.Color]::White)
$status = New-Label 'Closing the launcher...' 142 10 $false ([System.Drawing.Color]::FromArgb(160, 166, 180))

$track = New-Object System.Windows.Forms.Panel
$track.BackColor = [System.Drawing.Color]::FromArgb(40, 44, 58)
$track.Size = New-Object System.Drawing.Size(360, 10)
$track.Location = New-Object System.Drawing.Point(50, 186)
$fill = New-Object System.Windows.Forms.Panel
$fill.BackColor = $accent
$fill.Size = New-Object System.Drawing.Size(0, 10)
$track.Controls.Add($fill)
$f.Controls.Add($track)
$pct = New-Label '0%' 202 9 $false ([System.Drawing.Color]::FromArgb(160, 166, 180))
$note = New-Label 'Minecraft keeps running while the launcher updates.' 226 8 $false ([System.Drawing.Color]::FromArgb(110, 116, 130))

$script:log = Join-Path $env:TEMP 'epic-launcher-update.log'
function Log($m) { try { Add-Content -Path $script:log -Value ("[" + (Get-Date -Format 'HH:mm:ss') + "] " + $m) } catch {} }
Log "Update to $Version, installer $Installer, app $App, launcher pid $LauncherPid"

# The old launcher must be fully closed before the installer replaces its files.
function Stop-OldLauncher {
  if ($LauncherPid -gt 0) {
    $deadline = (Get-Date).AddSeconds(15)
    while ((Get-Process -Id $LauncherPid -ErrorAction SilentlyContinue) -and (Get-Date) -lt $deadline) { Start-Sleep -Milliseconds 200; [System.Windows.Forms.Application]::DoEvents() }
  }
  $dir = Split-Path -Parent $App
  $left = Get-Process -ErrorAction SilentlyContinue | Where-Object { try { $_.Path -and $_.Path.StartsWith($dir, [System.StringComparison]::OrdinalIgnoreCase) } catch { $false } }
  foreach ($p in $left) { Log "Closing leftover process $($p.Id) $($p.Path)"; try { $p.Kill() } catch {} }
  if ($left) { Start-Sleep -Milliseconds 800 }
}

function Open-App {
  $exe = $App
  if (-not (Test-Path $exe)) { $exe = Join-Path $env:LOCALAPPDATA 'Programs\epic-launcher\Epic Launcher.exe' }
  if (Test-Path $exe) { Log "Starting $exe"; try { Start-Process -FilePath $exe } catch { Log "Start failed: $_" } }
  else { Log 'Launcher exe not found after the update' }
}

$script:start = Get-Date
$script:proc = $null
$script:doneAt = $null
$script:value = 0.0
$script:phase = 'wait'

$timer = New-Object System.Windows.Forms.Timer
$timer.Interval = 80
$timer.Add_Tick({
  try {
    $t = ((Get-Date) - $script:start).TotalSeconds
    if ($script:phase -eq 'wait') {
      $target = 8 * [Math]::Min(1, $t / 1.2)
      if ($t -ge 0.6) {
        $timer.Stop()
        Stop-OldLauncher
        Log 'Running the installer silently'
        $script:proc = Start-Process -FilePath $Installer -ArgumentList '--updated', '/S' -PassThru
        $null = $script:proc.Handle
        $script:phase = 'silent'
        $script:start = Get-Date
        $status.Text = 'Installing new files...'
        $timer.Start()
      }
    } elseif (($script:phase -eq 'silent' -or $script:phase -eq 'visible') -and -not $script:proc.HasExited) {
      $target = 8 + 84 * (1 - [Math]::Exp(-$t / 20))
    } elseif ($script:phase -eq 'silent' -and $script:proc.ExitCode -ne 0) {
      # The quiet install failed: show the normal installer so the player can finish the update.
      Log "Silent install failed with code $($script:proc.ExitCode); opening the installer window"
      $status.Text = 'Finishing the update in the installer window...'
      $f.TopMost = $false
      Stop-OldLauncher
      $script:proc = Start-Process -FilePath $Installer -ArgumentList '--updated' -PassThru
      $null = $script:proc.Handle
      $script:phase = 'visible'
      $target = $script:value
    } else {
      if ($script:doneAt -eq $null) {
        $script:doneAt = Get-Date
        Log "Installer exited with code $($script:proc.ExitCode)"
        if ($script:proc.ExitCode -eq 0) { $status.Text = 'Done! Starting Epic Launcher...' }
        else { $status.Text = 'The update did not finish. Reopening Epic Launcher...' }
        Open-App
      }
      $target = 100
      if (((Get-Date) - $script:doneAt).TotalSeconds -ge 2.5) { $timer.Stop(); $f.Close() }
    }
    $script:value = $script:value + ($target - $script:value) * 0.25
    if ($target -eq 100 -and $script:value -gt 99.5) { $script:value = 100 }
    $fill.Width = [int](360 * $script:value / 100)
    $pct.Text = ([int]$script:value).ToString() + '%'
  } catch {
    Log "Update window error: $_"
    $timer.Stop()
    try { Start-Process -FilePath $Installer -ArgumentList '--updated' } catch { Open-App }
    $f.Close()
  }
})
$f.Add_Shown({ $timer.Start() })
try { [void]$f.ShowDialog() } catch {
  Log "Window failed: $_"
  Stop-OldLauncher
  $p = Start-Process -FilePath $Installer -ArgumentList '--updated' -PassThru -Wait
  Open-App
}
