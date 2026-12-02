@echo off
setlocal
title TV Launcher Helper
cd /d "%~dp0"

if not exist "tools\platform-tools\adb.exe" (
  echo Downloading Android platform-tools ^(official, ~10 MB^)...
  if not exist tools mkdir tools
  curl -L -o tools\platform-tools.zip https://dl.google.com/android/repository/platform-tools-latest-windows.zip
  tar -xf tools\platform-tools.zip -C tools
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