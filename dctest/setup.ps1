# Epic Client Discord setup.
# Adds channels, roles, rules, updates, tickets and the logo through a bot that you own. The bot stays for the tickets.
# It never deletes anything. Running it again adds what is missing, puts the emojis in front of the
# names below, and updates the bot's own texts.
# The bot token is read from the clipboard. It goes to discord.com, and to epicstudios.vercel.app, which
# answers the ticket buttons and keeps it encrypted. It isn't saved on this PC.
param(
  [string]$Token,
  [string]$Api = 'https://discord.com/api/v10',
  [string]$Tickets = 'https://epicstudios.vercel.app/api/discord',
  [switch]$Yes
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
$Site = 'https://epicstudios.vercel.app/epic-client.html'
$YouTube = 'https://www.youtube.com/@EpicClientOfficial'

# ---------- What the server gets ----------
# The emoji goes in front of the name. To find something on the server, only the plain name counts.
$Roles = @(
  @{ name = 'Owner'; emoji = '👑'; color = 0xC061FF; permissions = '0' }
  # Mod: kick, ban, time out, delete messages, manage threads and nicknames, voice moderation, audit log
  @{ name = 'Mod'; emoji = '🔨'; color = 0x3DDC84; permissions = [string](2L + 4L + 128L + 8192L + 4194304L + 8388608L + 16777216L + 134217728L + 17179869184L + 1099511627776L) }
  @{ name = 'Media'; emoji = '🎬'; color = 0xFF5C5C; permissions = '0' }
  @{ name = 'Elite'; emoji = '💎'; color = 0xFFB52E; permissions = '0' }
)
# kind: open = everyone writes, read = everyone reads, ticket = like read, but people can write in their own ticket,
# staff = only Mods see it. type: 0 text, 2 voice.
$Layout = @(
  @{ name = 'START HERE'; emoji = '📌'; channels = @(
    @{ name = 'welcome'; emoji = '👋'; kind = 'read'; topic = 'What Epic Client is and where to go' }
    @{ name = 'rules'; emoji = '📜'; kind = 'read'; topic = 'Please read before you chat' }
    @{ name = 'announcements'; emoji = '📢'; kind = 'read'; topic = 'News about Epic Client' }
    @{ name = 'updates'; emoji = '🚀'; kind = 'read'; topic = 'What is new in every version' }
    @{ name = 'download'; emoji = '📥'; kind = 'read'; topic = 'Get Epic Client for Windows, Linux and Android' }
  ) }
  @{ name = 'COMMUNITY'; emoji = '🌍'; was = 'Text Channels'; channels = @(
    @{ name = 'general'; emoji = '💬'; kind = 'open'; topic = 'Talk about Epic Client and Minecraft' }
    @{ name = 'find-players'; emoji = '🤝'; kind = 'open'; topic = 'Find people to play with' }
    @{ name = 'clips-and-screenshots'; emoji = '📸'; kind = 'open'; topic = 'Your Epic Rewind videos and screenshots' }
    @{ name = 'off-topic'; emoji = '🎲'; kind = 'open'; topic = 'Everything else' }
  ) }
  @{ name = 'HELP'; emoji = '🆘'; channels = @(
    @{ name = 'tickets'; emoji = '🎫'; kind = 'ticket'; topic = 'Report a bug, a player or staff in private' }
    @{ name = 'help'; emoji = '❓'; kind = 'open'; topic = 'Ask for help with Epic Client' }
    @{ name = 'bug-reports'; emoji = '🐛'; kind = 'open'; topic = 'Tell us what broke' }
    @{ name = 'suggestions'; emoji = '💡'; kind = 'open'; topic = 'Ideas for new mods and features' }
  ) }
  @{ name = 'VOICE'; emoji = '🎧'; was = 'Voice Channels'; channels = @(
    @{ name = 'General'; emoji = '🔊'; kind = 'open'; type = 2 }
    @{ name = 'Gaming 1'; emoji = '🎮'; kind = 'open'; type = 2 }
    @{ name = 'Gaming 2'; emoji = '🎮'; kind = 'open'; type = 2 }
  ) }
  @{ name = 'STAFF'; emoji = '🔒'; kind = 'staff'; channels = @(
    @{ name = 'mod-chat'; emoji = '🔐'; kind = 'staff'; topic = 'Only Mods and the owner see this' }
    @{ name = 'ticket-list'; emoji = '📋'; kind = 'staff'; topic = 'Every ticket, open and closed' }
  ) }
)
# {#name} becomes a link to that channel.
$Texts = @(
  @{ channel = 'welcome'; title = '👋 Welcome to Epic Client'; url = $Site; text = @"
Epic Client is a free Minecraft: Java Edition client and launcher in one.

✨ **What you get**
🧩 130 built-in mods: press **Right Shift** in the game
🎬 **Epic Rewind**: record your game and film it later from any angle
🤝 **Friends**: chat and invite friends into your own world
📦 Mods, modpacks and shaders from Modrinth in one click
🔧 Fabric, Forge, NeoForge and Quilt

🧭 **Where to go**
📜 Read {#rules} first
📥 Get the client in {#download}
🚀 See what's new in {#updates}
💬 Say hi in {#general}
❓ Something not working? Ask in {#help}
🎫 Report a bug, a player or staff in private in {#tickets}
"@ }
  @{ channel = 'rules'; title = '📜 Rules'; text = @"
💜 **1. Be kind.** No harassment, hate speech, threats or slurs.
🔇 **2. No spam.** No message floods, mass pings or random links.
🚫 **3. No advertising** of other servers or products without asking a Mod, including in DMs.
🧼 **4. Keep it safe for everyone.** No NSFW, gore or shocking content.
🦠 **5. No cheats, stolen accounts or malware.** Don't share or ask for them.
🔐 **6. Protect private information.** Never post anyone's personal details, and never share your password. Staff will never ask for it.
📥 **7. Only download Epic Client from {#download}.** Copies from other places may be unsafe.
📌 **8. Use the right channel** and listen to the Mods.

Breaking the rules can lead to a time out, a kick or a ban. [Discord's Community Guidelines](https://discord.com/guidelines) also apply.
"@ }
  @{ channel = 'download'; title = '📥 Download Epic Client'; url = "$Site#download"; text = @"
🚀 **[Get Epic Client from the official website]($Site#download)**

💻 **Windows** 10 and 11
🐧 **Linux**: .deb package for Ubuntu, Debian and Mint
📱 **Android** 8 and newer, 64-bit phones

Epic Client is free and updates itself.

🔰 **Windows says "Windows protected your PC"?** That shows because the app isn't code-signed yet. Click **More info**, then **Run anyway**.

🎥 Videos: [Epic Client on YouTube]($YouTube)

Not affiliated with Mojang or Microsoft.
"@ }
  @{ channel = 'help'; title = '❓ How to get help fast'; text = @"
Tell us:
🔢 your Epic Client version
🧱 your Minecraft version and loader, like 1.21.1 Fabric
💻 Windows, Linux or Android
📸 what you did and what happened, with a screenshot if you can

🔐 Remove anything private from screenshots and logs before you post them.
"@ }
  @{ channel = 'bug-reports'; title = '🐛 How to report a bug'; text = @"
Copy this and fill it in:
``````
Epic Client version:
Minecraft version and loader:
Windows, Linux or Android:
What I did:
What happened:
What should have happened:
``````
🎫 Want to report it in private? Open a ticket in {#tickets}.
🔐 Remove anything private from screenshots and logs before you post them.
"@ }
)

# ---------- Discord ----------
$script:Tok = $null
function Api([string]$Method, [string]$Path, $Body) {
  for ($try = 1; ; $try++) {
    $a = @{ Method = $Method; Uri = "$Api$Path"; UseBasicParsing = $true
      UserAgent = 'DiscordBot (https://epicstudios.vercel.app, 1.0)'; Headers = @{ Authorization = "Bot $($script:Tok)" } }
    if ($null -ne $Body) {
      $a.ContentType = 'application/json; charset=utf-8'
      $a.Body = [Text.Encoding]::UTF8.GetBytes((ConvertTo-Json -InputObject $Body -Depth 10 -Compress))
    }
    try {
      $r = Invoke-WebRequest @a
      # Windows PowerShell guesses the wrong text encoding, so read the bytes as UTF-8.
      $text = [Text.Encoding]::UTF8.GetString($r.RawContentStream.ToArray())
      if (-not $text) { return }
      $o = ConvertFrom-Json $text
      return $o
    } catch {
      $resp = $_.Exception.Response
      $code = if ($resp) { [int]$resp.StatusCode } else { 0 }
      $detail = [string]$_.ErrorDetails.Message
      if (-not $detail -and $resp -and $resp.GetResponseStream) {
        try {
          $stream = $resp.GetResponseStream(); if ($stream.CanSeek) { $stream.Position = 0 }
          $detail = (New-Object IO.StreamReader($stream)).ReadToEnd()
        } catch { }
      }
      if ($code -eq 429 -and $try -le 8) {
        $wait = 3; try { $wait = [double](ConvertFrom-Json $detail).retry_after } catch { }
        if ($wait -gt 120) { throw "Discord asks to wait $([int]$wait) seconds. Please run this again later." }
        Start-Sleep -Milliseconds ([int]($wait * 1000) + 300); continue
      }
      # Only repeat requests that can't create something twice.
      if (($code -ge 500 -or $code -eq 0) -and $Method -ne 'POST' -and $try -le 3) { Start-Sleep -Seconds 2; continue }
      $e = New-Object Exception("Discord answered $code to $Method ${Path}: $(if ($detail) { $detail } else { $_.Exception.Message })")
      $e.Data['code'] = $code
      throw $e
    }
  }
}
# 'Mod', '🔨 Mod' and '🔨・mod' all have the same plain name.
function Plain([string]$n) { ($n -replace '^[^\p{L}\p{N}]+', '').ToLowerInvariant() }
function Same([string]$a, [string]$b) { [string]::Equals((Plain $a), (Plain $b), [StringComparison]::Ordinal) }
function Exact([string]$a, [string]$b) { [string]::Equals($a, $b, [StringComparison]::Ordinal) }
function Say($t, $c = 'Gray') { Write-Host $t -ForegroundColor $c }

function Main {
  Say "`n  Epic Client Discord setup`n" Magenta

  # 1. Token
  while ($true) {
    if ($Token) { $script:Tok = $Token } else {
      Say 'On the Bot page, press Reset Token and then Copy. Do not paste it anywhere.' White
      [void](Read-Host 'When it is copied, press Enter here')
      $script:Tok = ([string](Get-Clipboard -Raw)).Trim()
      if ($script:Tok -notmatch '^[\w-]{20,}\.[\w-]{5,}\.[\w-]{20,}$') { Say "That isn't a bot token. Please copy it again.`n" Yellow; continue }
      Set-Clipboard -Value ' '
    }
    try { $me = Api GET '/users/@me'; $app = Api GET '/applications/@me'; break }
    catch {
      if ($_.Exception.Data['code'] -ne 401 -or $Token) { throw }
      Say "Discord doesn't accept that token. Press Reset Token and copy the new one.`n" Yellow
    }
  }
  Say "Connected as the bot $($me.username)." Green

  # 2. Server
  $guilds = @(Api GET '/users/@me/guilds')
  if (-not $guilds.Count) {
    Say "`nA Discord page opens now. Choose your Epic Client server, then press Continue and Authorize." White
    $url = "https://discord.com/oauth2/authorize?client_id=$($app.id)&scope=bot&permissions=8"
    Say $url
    if (-not $Yes) { try { Start-Process $url } catch { Say 'Please open that link yourself.' Yellow } }
    Say 'Waiting for the bot to join...'
    for ($i = 0; $i -lt 200 -and -not $guilds.Count; $i++) { Start-Sleep -Seconds 3; $guilds = @(Api GET '/users/@me/guilds') }
    if (-not $guilds.Count) { throw 'The bot was not added within 10 minutes. Run START.bat again when you are ready.' }
  }
  $pick = $guilds[0]
  if ($guilds.Count -gt 1) {
    for ($i = 0; $i -lt $guilds.Count; $i++) { Say "  $($i + 1). $($guilds[$i].name)" }
    do { $n = 0; [void][int]::TryParse((Read-Host 'Number of the server to set up'), [ref]$n) } until ($n -ge 1 -and $n -le $guilds.Count)
    $pick = $guilds[$n - 1]
  }
  if (-not $Yes) {
    if ((Read-Host "`nSet up the server '$($pick.name)'? Type Y and press Enter") -notmatch '^\s*y') { Say 'Nothing was changed.' Yellow; return }
  }
  $g = "/guilds/$($pick.id)"
  $guild = Api GET $g

  # 3. Roles
  Say "`nRoles" White
  $have = @(Api GET "$g/roles")
  $roleId = @{}
  # A bot can only change roles below its own, and it lands at the bottom each time it joins.
  $mine = @($have | Where-Object { $h = $_; @($Roles | Where-Object { (Same $_.name $h.name) -and -not (Exact "$($_.emoji) $($_.name)" $h.name) }).Count })
  $changed = $mine.Count
  for ($i = 0; $mine.Count; $i++) {
    $ids = @((Api GET "$g/members/$($me.id)").roles)
    $have = @(Api GET "$g/roles")
    $top = ($have | Where-Object { $_.id -in $ids } | Measure-Object position -Maximum).Maximum
    $above = @($have | Where-Object { $_.id -in $mine.id -and $_.position -ge $top })
    if (-not $above.Count) { break }
    Say "  In Discord, open Server Settings > Roles, drag the role '$($me.username)' to the very top and save." Yellow
    if ($Yes) { if ($i -ge 9) { throw 'The bot role is still too low.' }; Start-Sleep -Milliseconds 200; continue }
    if ((Read-Host '  Then press Enter here (or type S to skip the role names)') -match '^\s*s') { break }
  }
  foreach ($r in $Roles) {
    $name = "$($r.emoji) $($r.name)"
    $x = $have | Where-Object { Same $_.name $r.name } | Select-Object -First 1
    if ($x) {
      if (Exact $x.name $name) { Say "  kept     $($r.name)" }
      else {
        try { [void](Api PATCH "$g/roles/$($x.id)" @{ name = $name }); Say "  renamed  $($r.name)" Green }
        catch { Say "  Could not rename the role $($r.name)." Yellow }
      }
    }
    else { $x = Api POST "$g/roles" @{ name = $name; color = $r.color; permissions = $r.permissions; hoist = $true; mentionable = $false }; $changed++; Say "  added    $($r.name)" Green }
    $roleId[$r.name] = $x.id
  }
  if ($changed) { try {
    $n = $Roles.Count
    $order = @(foreach ($r in $Roles) { @{ id = $roleId[$r.name]; position = $n }; $n-- })
    [void](Api PATCH "$g/roles" $order)
  } catch { Say '  Could not sort the roles. In Server Settings > Roles, drag them into this order: Owner, Mod, Media, Elite.' Yellow } }
  if ($roleId['Owner'] -in @((Api GET "$g/members/$($guild.owner_id)").roles)) { Say '  kept     your Owner role' }
  else { try { [void](Api PUT "$g/members/$($guild.owner_id)/roles/$($roleId['Owner'])"); Say '  gave you the Owner role' Green }
  catch { Say '  Could not give you the Owner role. You can add it to yourself in Discord.' Yellow } }

  # 4. Channels
  Say "`nChannels" White
  $all = @(Api GET "$g/channels")
  $talk = 2048L + 34359738368L + 68719476736L + 274877906944L   # send messages, make threads, write in threads
  $perm = @{
    open  = @()
    read  = @(@{ id = $pick.id; type = 0; allow = '0'; deny = [string]$talk })
    ticket = @(@{ id = $pick.id; type = 0; allow = '274877906944'; deny = [string](2048L + 34359738368L + 68719476736L) })
    staff = @(@{ id = $pick.id; type = 0; allow = '0'; deny = '1024' }, @{ id = $roleId['Mod']; type = 0; allow = '1024'; deny = '0' })
  }
  $chanId = @{}
  $sort = @(); $pos = 0; $catPos = 0
  foreach ($cat in $Layout) {
    $catName = "$($cat.emoji) $($cat.name)"
    $c = $all | Where-Object { $_.type -eq 4 -and (Same $_.name $cat.name) } | Select-Object -First 1
    if (-not $c -and $cat.was) {
      $c = $all | Where-Object { $_.type -eq 4 -and (Same $_.name $cat.was) } | Select-Object -First 1
    }
    if ($c -and -not (Exact $c.name $catName)) { [void](Api PATCH "/channels/$($c.id)" @{ name = $catName }) }
    if (-not $c) {
      $kind = if ($cat.kind) { $cat.kind } else { 'open' }
      $c = Api POST "$g/channels" @{ name = $catName; type = 4; permission_overwrites = @($perm[$kind]) }
    }
    Say "  $($cat.name)"
    $sort += @{ id = $c.id; position = $catPos++ }
    foreach ($ch in $cat.channels) {
      $type = if ($ch.type) { $ch.type } else { 0 }
      # Type 5 is a text channel that was turned into an announcement channel.
      # Discord turns spaces in text channel names into dashes, so these get a dot instead.
      $name = if ($type -eq 0) { "$($ch.emoji)・$($ch.name)" } else { "$($ch.emoji) $($ch.name)" }
      $x = $all | Where-Object { (Same $_.name $ch.name) -and ($_.type -eq $type -or ($type -eq 0 -and $_.type -eq 5)) } | Select-Object -First 1
      if ($x) {
        $change = @{}
        if (-not $x.parent_id) { $change.parent_id = $c.id }
        if (-not (Exact $x.name $name)) { $change.name = $name }
        if ($change.Count) { [void](Api PATCH "/channels/$($x.id)" $change) }
        if ($change.name) { Say "    renamed  $($ch.name)" Green } else { Say "    kept     $($ch.name)" }
      } else {
        $b = @{ name = $name; type = $type; parent_id = $c.id; permission_overwrites = @($perm[$ch.kind]) }
        if ($ch.topic) { $b.topic = $ch.topic }
        $x = Api POST "$g/channels" $b
        Say "    added    $($ch.name)" Green
      }
      if ($type -eq 0) { $chanId[$ch.name] = $x.id }
      $sort += @{ id = $x.id; position = $pos++ }
    }
  }
  try { [void](Api PATCH "$g/channels" $sort) } catch { Say '  Could not sort the channels. You can drag them in Discord.' Yellow }

  # 5. Texts
  Say "`nTexts" White
  foreach ($t in $Texts) {
    $id = $chanId[$t.channel]
    $text = [regex]::Replace($t.text.Replace("`r", ''), '\{#([\w-]+)\}', { param($m) "<#$($chanId[$m.Groups[1].Value])>" })
    $embed = @{ title = $t.title; description = $text; color = 0x8B5CF6 }
    if ($t.url) { $embed.url = $t.url }
    $msg = @{ embeds = @($embed); allowed_mentions = @{ parse = @() } }
    $old = @(Api GET "/channels/$id/messages?limit=100") | Where-Object { $_.author.id -eq $me.id -and @($_.embeds).Count } | Select-Object -Last 1
    if ($old) { [void](Api PATCH "/channels/$id/messages/$($old.id)" $msg); Say "  updated  #$($t.channel)" }
    else {
      $new = Api POST "/channels/$id/messages" $msg
      if ($t.channel -in 'help', 'bug-reports') { try { [void](Api PUT "/channels/$id/pins/$($new.id)") } catch { Say "  Could not pin the text in #$($t.channel)." Yellow } }
      Say "  posted   #$($t.channel)" Green
    }
  }

  # Every version of Epic Client, oldest first, each in its own message. updates.json holds the texts.
  $upd = $chanId['updates']
  $all = [IO.File]::ReadAllText((Join-Path $PSScriptRoot 'updates.json'), [Text.Encoding]::UTF8) | ConvertFrom-Json
  $seen = @(Api GET "/channels/$upd/messages?limit=100") | ForEach-Object { $_.embeds } | ForEach-Object { if ($_.title -match 'Epic Client (\d+\.\d+\.\d+)') { $Matches[1] } }
  $todo = @($all | Where-Object { $_.version -notin $seen })
  $n = 0
  foreach ($u in $todo) {
    $n++; Write-Host "`r  posting  #updates: version $($u.version) ($n of $($todo.Count))      " -NoNewline
    # ConvertFrom-Json turns the date into a date object in some PowerShell versions.
    $when = if ($u.date -is [datetime]) { $u.date.ToUniversalTime().ToString('yyyy-MM-ddTHH:mm:ssZ') } else { $u.date }
    [void](Api POST "/channels/$upd/messages" @{ allowed_mentions = @{ parse = @() }
      embeds = @(@{ title = "🚀 Epic Client $($u.version): $($u.title)"; url = $Site; description = $u.text; color = 0x8B5CF6; timestamp = $when }) })
  }
  if ($n) { Write-Host ''; Say "  posted   $n versions in #updates" Green } else { Say '  kept     #updates' }

  # The webhook lets the release of a new version post in #updates by itself, without this bot.
  $hook = @(Api GET "/channels/$upd/webhooks") | Where-Object { $_.name -eq 'Epic Client Updates' -and $_.token } | Select-Object -First 1
  if (-not $hook) {
    $b = @{ name = 'Epic Client Updates' }
    $pic = Join-Path $PSScriptRoot 'logo.png'
    if (Test-Path $pic) { $b.avatar = 'data:image/png;base64,' + [Convert]::ToBase64String([IO.File]::ReadAllBytes($pic)) }
    $hook = Api POST "/channels/$upd/webhooks" $b
  }

  # 6. Logo, only when the server has none
  $logo = Join-Path $PSScriptRoot 'logo.png'
  if ($guild.icon) { Say "`nLogo: kept the one you have" }
  elseif (Test-Path $logo) {
    try { [void](Api PATCH $g @{ icon = 'data:image/png;base64,' + [Convert]::ToBase64String([IO.File]::ReadAllBytes($logo)) }); Say "`nLogo: added" Green }
    catch { Say "`nCould not set the logo. In Server Settings, upload logo.png from this folder." Yellow }
  }

  # 7. Check
  $names = @(Api GET "$g/channels") | ForEach-Object { $_.name }
  $missing = @($Layout | ForEach-Object { $_.name; $_.channels | ForEach-Object { $_.name } } | Where-Object { $n = $_; -not @($names | Where-Object { Same $_ $n }).Count })
  if ($missing.Count) { throw "These channels are missing: $($missing -join ', '). Please run START.bat again." }

  # 8. Tickets: the website answers the buttons, so it gets the token and the channels
  Say "`nTickets" White
  $body = @{ setup = @{ token = $script:Tok; guild = $pick.id; channel = $chanId['tickets']; list = $chanId['ticket-list']; mod = $roleId['Mod'] } }
  try {
    [void](Invoke-WebRequest -Method POST -Uri $Tickets -UseBasicParsing -TimeoutSec 60 -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes((ConvertTo-Json $body -Depth 5 -Compress))))
    Say '  ready    #tickets' Green
  } catch {
    $why = [string]$_.ErrorDetails.Message
    Say "  The ticket buttons are not connected yet. $(if ($why) { $why } else { $_.Exception.Message })" Yellow
    Say '  Everything else is done. Send Claude a screenshot of this.' Yellow
  }
  Say "`nDone! Your server is ready." Green
  Say 'Keep the bot in your server, because the tickets need it. If you press Reset Token again, run START.bat again after it.'

  # 9. Future versions
  Say "`nNew versions can post in #updates by themselves" White
  $link = "$Api/webhooks/$($hook.id)/$($hook.token)"
  try { [void](Api GET "/webhooks/$($hook.id)/$($hook.token)") }
  catch {
    Say 'The link for this does not work. Tell Claude that this happened.' Yellow
    return
  }
  if ($Yes) { Say 'The link works.' Green; return }
  if ((Read-Host 'Set that up now? You only need this once. Type Y and press Enter') -notmatch '^\s*y') { return }
  Set-Clipboard -Value $link
  $page = 'https://github.com/EpicLegendOP-1/EpicLauncher/settings/secrets/actions/new'
  Say "`
A GitHub page opens. The secret link is already copied, so keep it private." White
  Say '  1. In the Name box, type:   DISCORD_UPDATES_WEBHOOK'
  Say '  2. Click the Secret box and press Ctrl + V'
  Say '  3. Press Add secret'
  Say $page
  try { Start-Process $page } catch { Say 'Please open that link yourself.' Yellow }
  [void](Read-Host "`nWhen you see the secret in the list on GitHub, press Enter here")
  Set-Clipboard -Value ' '
  Say 'All set. The next version posts by itself.' Green
}

try { Main } catch {
  Say "`nIt stopped: $($_.Exception.Message)" Red
  Say 'Nothing was deleted. You can run START.bat again, and it continues where it stopped.' Yellow
  exit 1
} finally { $script:Tok = $null }
