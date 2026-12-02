# TV Launcher helper for Windows. No installs needed (start.bat downloads adb).
 $ErrorActionPreference = "Continue"
 $root = Split-Path -Parent $MyInvocation.MyCommand.Path
 $adb  = Join-Path $root "tools\platform-tools\adb.exe"
 $script:tvEndpoint = ""
 $pkg  = "uz.tvlauncher"

 $protected = @(
  "android","com.android.settings","com.android.tv.settings","com.android.systemui",
  "com.android.packageinstaller","com.google.android.packageinstaller","com.android.permissioncontroller",
  "com.android.vending","com.google.android.gms","com.google.android.gsf","com.android.bluetooth",
  "com.android.providers.media","com.android.providers.tv","com.android.externalstorage",
  "com.android.inputmethod.latin","uz.tvlauncher"
)

function Test-Protected([string]$p) {
  if ($protected -contains $p) { return $true }
  if ($p -match "launcher|systemui|inputmethod|packageinstaller") { return $true }
  return $false
}

function Test-TvEndpoint([string]$endpoint) {
  if ($endpoint -notmatch '^(\d{1,3}\.){3}\d{1,3}:\d{1,5}$') { return $false }
  $parts = $endpoint.Split(':')
  foreach ($octet in $parts[0].Split('.')) {
    if ([int]$octet -gt 255) { return $false }
  }
  $port = [int]$parts[1]
  return ($port -ge 1 -and $port -le 65535)
}

function Invoke-TvAdb {
  & $adb -s $script:tvEndpoint @args
}

function Connect-Tv {
  if ([string]::IsNullOrWhiteSpace($script:tvEndpoint)) {
    $candidate = (Read-Host "TV IP:PORT (Wireless debugging screen; legacy ADB usually uses port 5555)").Trim()
    if (-not (Test-TvEndpoint $candidate)) {
      Write-Host "Invalid address. Enter an IPv4 address and port, for example 192.168.1.50:5555."
      return $false
    }
    $script:tvEndpoint = $candidate
  }
  Write-Host "Connecting to $script:tvEndpoint ..."
  $connectResult = (& $adb connect $script:tvEndpoint 2>&1) | Out-String
  Write-Host $connectResult.Trim()
  if ($connectResult -match "unauthorized") {
    Write-Host "TV shows 'unauthorized': accept the debugging prompt ON THE TV (OK button)."
    return $false
  }
  $state = (& $adb -s $script:tvEndpoint get-state 2>$null) | Out-String
  if ($state -match "unauthorized") {
    Write-Host "TV shows 'unauthorized': accept the debugging prompt ON THE TV (OK button)."
    return $false
  }
  if ($LASTEXITCODE -ne 0 -or $state.Trim() -ne "device") {
    Write-Host ""
    Write-Host "NOT connected. Steps:"
    Write-Host " 1. TV Settings > Device Preferences > About > Build: press OK 7 times."
    Write-Host " 2. Back > Developer options > enable USB/Network debugging."
    Write-Host " 3. Android 11+: run menu item [7] Pair first (6-digit code)."
    Write-Host " 4. Try again."
    return $false
  }
  return $true
}

function Tv-Info {
  if (-not (Connect-Tv)) { return }
  Write-Host ("Model   : " + (Invoke-TvAdb shell getprop ro.product.model))
  Write-Host ("Brand   : " + (Invoke-TvAdb shell getprop ro.product.brand))
  Write-Host ("Android : " + (Invoke-TvAdb shell getprop ro.build.version.release) + " (API " + (Invoke-TvAdb shell getprop ro.build.version.sdk) + ")")
  $mi = (Invoke-TvAdb shell cat /proc/meminfo) | Select-Object -First 1
  Write-Host ("Memory  : " + $mi)
}

function Install-Apk {
  if (-not (Connect-Tv)) { return }
  $apk = (Read-Host "APK path (drag the file into this window, press Enter)").Trim().Trim('"')
  if (-not (Test-Path $apk)) { Write-Host "File not found: $apk"; return }
  Invoke-TvAdb install -r "$apk"
  Write-Host "If INSTALL_FAILED_UPDATE_INCOMPATIBLE: uninstall the old version once, then run again."
}

function Set-Home {
  if (-not (Connect-Tv)) { return }
  Write-Host "Setting $pkg as HOME..."
  Invoke-TvAdb shell cmd package set-home-activity "$pkg/.MainActivity"
  if ($LASTEXITCODE -eq 0) {
    Write-Host "If the TV does not switch automatically, press HOME and pick 'TV Launcher' > Always."
  } else {
    Write-Host "The TV rejected the command. Press HOME and pick 'TV Launcher' > Always."
  }
}

function Enable-Accessibility {
  if (-not (Connect-Tv)) { return }
  $cur = ([string](Invoke-TvAdb shell settings get secure enabled_accessibility_services)).Trim()
  if ($cur.Length -gt 0 -and $cur -notmatch "uz\.tvlauncher") {
    $new = "$cur`:$pkg/.ReturnHomeService"
  } else {
    $new = "$pkg/.ReturnHomeService"
  }
  Invoke-TvAdb shell settings put secure enabled_accessibility_services $new
  Invoke-TvAdb shell settings put secure accessibility_enabled 1
  Write-Host "Home guard service enabled."
}

function Debloat {
  if (-not (Connect-Tv)) { return }
  $stamp = Get-Date -Format "yyyyMMdd-HHmmss"
  $backupDir = Join-Path $root ("backups\backup-" + $stamp)
  New-Item -ItemType Directory -Force -Path $backupDir | Out-Null
  Invoke-TvAdb shell pm list packages | Out-File (Join-Path $backupDir "all-packages.txt")
  Invoke-TvAdb shell pm list packages -d | Out-File (Join-Path $backupDir "disabled-packages.txt")
  Write-Host ("Backup saved to: " + $backupDir)

  $known = @("com.google.android.videos","com.amazon.amazonvideo.livingroom","com.google.android.play.games")
  $all = Invoke-TvAdb shell pm list packages | ForEach-Object { ([string]$_).Replace("package:","").Trim() }
  $candidates = @()
  foreach ($p in $all) {
    if (-not (Test-Protected $p)) {
      if (($known -contains $p) -or ($p -match "demo|advertising")) { $candidates += $p }
    }
  }
  if ($candidates.Count -eq 0) { Write-Host "No debloat candidates found."; return }
  $removed = @()
  foreach ($p in $candidates) {
    $a = Read-Host ("Disable '" + $p + "'? (y/N)")
    if ($a -eq "y") {
      Invoke-TvAdb shell pm uninstall -k --user 0 $p
      $removed += $p
    }
  }
  if ($removed.Count -gt 0) {
    $removed | Out-File (Join-Path $backupDir "removed.txt")
    Write-Host "Removed list saved. Restore = menu item [6]."
  }
}

function Restore-Debloat {
  if (-not (Connect-Tv)) { return }
  $f = (Read-Host "Path of backups\...\removed.txt (drag the file here)").Trim().Trim('"')
  if (-not (Test-Path $f)) { Write-Host "File not found."; return }
  Get-Content $f | ForEach-Object {
    $p = ([string]$_).Trim()
    if ($p.Length -eq 0) { return }
    if ($p -notmatch '^[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+$') {
      Write-Host "Skipping invalid package name: $p"
      return
    }
    Invoke-TvAdb shell pm install-existing $p
  }
  Write-Host "Restore finished."
}

function Pair-Tv {
  $target = (Read-Host "Pairing IP:PORT from the TV 'Wireless debugging > Pair device' screen").Trim()
  if (-not (Test-TvEndpoint $target)) {
    Write-Host "Invalid pairing address."
    return
  }
  $code = Read-Host "6-digit pairing code"
  & $adb pair $target $code
  if ($LASTEXITCODE -ne 0) {
    Write-Host "Pairing failed. Check the pairing code and try again."
    return
  }
  $endpoint = (Read-Host "Connection IP:PORT from the main Wireless debugging screen (not the pairing screen)").Trim()
  if (-not (Test-TvEndpoint $endpoint)) {
    Write-Host "Invalid connection address. Run menu item [7] again."
    return
  }
  $script:tvEndpoint = $endpoint
  if (-not (Connect-Tv)) {
    Write-Host "Paired, but connection failed. Check that Wireless debugging is still enabled."
  } else {
    Write-Host "Paired and connected to $script:tvEndpoint."
  }
}

function Open-Guide {
  Start-Process (Join-Path $root "guide.html")
}

do {
  Write-Host ""
  Write-Host "=== TV Launcher Helper ==="
  Write-Host " 1) TV info (ADB)"
  Write-Host " 2) Install APK"
  Write-Host " 3) Set as HOME app"
  Write-Host " 4) Enable Home guard (accessibility)"
  Write-Host " 5) Debloat (reversible, with backup)"
  Write-Host " 6) Restore debloated apps"
  Write-Host " 7) Pair (Android 11+ wireless debugging)"
  Write-Host " 8) No-ADB guide (browser)"
  Write-Host " q) Exit"
  $c = Read-Host "Choose"
  switch ($c) {
    "1" { Tv-Info }
    "2" { Install-Apk }
    "3" { Set-Home }
    "4" { Enable-Accessibility }
    "5" { Debloat }
    "6" { Restore-Debloat }
    "7" { Pair-Tv }
    "8" { Open-Guide }
  }
} while ($c -ne "q")