param([string]$Installer, [string]$App, [string]$Version, [string]$Logo)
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
  $pic.Image = [System.Drawing.Image]::FromFile($Logo)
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

$script:start = Get-Date
$script:proc = $null
$script:doneAt = $null
$script:value = 0.0

$timer = New-Object System.Windows.Forms.Timer
$timer.Interval = 80
$timer.Add_Tick({
  $t = ((Get-Date) - $script:start).TotalSeconds
  if ($script:proc -eq $null) {
    if ($t -ge 1.2) {
      $script:proc = Start-Process -FilePath $Installer -ArgumentList '--updated', '/S' -PassThru
      $null = $script:proc.Handle
      $status.Text = 'Installing new files...'
    }
    $target = 8 * ($t / 1.2)
  } elseif (-not $script:proc.HasExited) {
    $ti = $t - 1.2
    $target = 8 + 84 * (1 - [Math]::Exp(-$ti / 20))
  } else {
    if ($script:doneAt -eq $null) {
      $script:doneAt = Get-Date
      if ($script:proc.ExitCode -eq 0) { $status.Text = 'Done! Starting Epic Launcher...' }
      else { $status.Text = 'The update did not finish. Reopening Epic Launcher...' }
      Start-Process -FilePath $App
    }
    $target = 100
    if (((Get-Date) - $script:doneAt).TotalSeconds -ge 2.5) { $timer.Stop(); $f.Close() }
  }
  $script:value = $script:value + ($target - $script:value) * 0.25
  if ($target -eq 100 -and $script:value -gt 99.5) { $script:value = 100 }
  $fill.Width = [int](360 * $script:value / 100)
  $pct.Text = ([int]$script:value).ToString() + '%'
})
$f.Add_Shown({ $timer.Start() })
[void]$f.ShowDialog()
