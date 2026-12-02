@echo off
setlocal
title TV Launcher Helper
cd /d "%~dp0"

if not exist "tools\platform-tools\adb.exe" (
  echo Downloading Android platform-tools ^(official, ~10 MB^)...
  if not exist tools mkdir tools
  curl.exe --fail --location --silent --show-error -o tools\platform-tools.zip https://dl.google.com/android/repository/platform-tools-latest-windows.zip
  if errorlevel 1 (
    echo ERROR: Could not download Android platform-tools.
    pause
    exit /b 1
  )
  tar -xf tools\platform-tools.zip -C tools
  if errorlevel 1 (
    echo ERROR: Could not extract Android platform-tools.
    del tools\platform-tools.zip
    pause
    exit /b 1
  )
  del tools\platform-tools.zip
)

if not exist "tools\platform-tools\adb.exe" (
  echo ERROR: adb.exe not found. Download platform-tools manually from
  echo https://developer.android.com/tools/releases/platform-tools
  pause
  exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "helper.ps1"
pause