# TV Launcher helper for Windows. No installs needed (start.bat downloads adb).
 $ErrorActionPreference = "Continue"
 $root = Split-Path -Parent $MyInvocation.MyCommand.Path
 $adb  = Join-Path $root "tools\platform-tools\adb.exe"
 $ip   = "192.168.0.106"   # your TV IP, change here if it changes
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

function Connect-Tv {
  Write-Host "Connecting to ${ip}:5555 ..."
  & $adb connect "${ip}:5555" | Out-Host
  $devs = (& $adb devices) | Out-String
  if ($devs -match "unauthorized") {
    Write-Host "TV shows 'unauthorized': accept the debugging prompt ON THE TV (OK button)."
    return $false
  }
  if ($devs -notmatch '(?m)\sdevice\s*$') {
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
  Write-Host ("Model   : " + (& $adb shell getprop ro.product.model))
  Write-Host ("Brand   : " + (& $adb shell getprop ro.product.brand))
  Write-Host ("Android : " + (& $adb shell getprop ro.build.version.release) + " (API " + (& $adb shell getprop ro.build.version.sdk) + ")")
  $mi = (& $adb shell cat /proc/meminfo) | Select-Object -First 1
  Write-Host ("Memory  : " + $mi)
}

function Install-Apk {
  if (-not (Connect-Tv)) { return }
  $apk = Read-Host "APK path (drag the file into this window, press Enter)"
  if (-not (Test-Path $apk)) { Write-Host "File not found: $apk"; return }
  & $adb install -r "$apk"
  Write-Host "If INSTALL_FAILED_UPDATE_INCOMPATIBLE: uninstall the old version once, then run again."
}

function Set-Home {
  if (-not (Connect-Tv)) { return }
  Write-Host "Setting $pkg as HOME..."
  & $adb shell cmd package set-home-activity "$pkg/.MainActivity"
  & $adb shell appops set $pkg APP_AUTO_START allow
  Write-Host "If the command failed: press HOME on the remote and pick 'TV Launcher' > Always."
}

function Enable-Accessibility {
  if (-not (Connect-Tv)) { return }
  $cur = ([string](& $adb shell settings get secure enabled_accessibility_services)).Trim()
  if ($cur.Length -gt 0 -and $cur -notmatch "uz\.tvlauncher") {
    $new = "$cur`:$pkg/.ReturnHomeService"
  } else {
    $new = "$pkg/.ReturnHomeService"
  }
  & $adb shell settings put secure enabled_accessibility_services $new
  & $adb shell settings put secure accessibility_enabled 1
  Write-Host "Home guard service enabled."
}

function Debloat {
  if (-not (Connect-Tv)) { return }
  $stamp = Get-Date -Format "yyyyMMdd-HHmmss"
  $backupDir = Join-Path $root ("backups\backup-" + $stamp)
  New-Item -ItemType Directory -Force -Path $backupDir | Out-Null
  & $adb shell pm list packages | Out-File (Join-Path $backupDir "all-packages.txt")
  & $adb shell pm list packages -d | Out-File (Join-Path $backupDir "disabled-packages.txt")
  Write-Host ("Backup saved to: " + $backupDir)

  $known = @("com.google.android.videos","com.amazon.amazonvideo.livingroom","com.google.android.play.games")
  $all = & $adb shell pm list packages | ForEach-Object { ([string]$_).Replace("package:","").Trim() }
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
      & $adb shell pm uninstall -k --user 0 $p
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
  $f = Read-Host "Path of backups\...\removed.txt (drag the file here)"
  if (-not (Test-Path $f)) { Write-Host "File not found."; return }
  Get-Content $f | ForEach-Object {
    $p = ([string]$_).Trim()
    if ($p.Length -gt 0) { & $adb shell pm install-existing $p }
  }
  Write-Host "Restore finished."
}

function Pair-Tv {
  $target = Read-Host "IP:PORT from the TV 'Wireless debugging > Pair device' screen"
  $code = Read-Host "6-digit pairing code"
  & $adb pair $target $code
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