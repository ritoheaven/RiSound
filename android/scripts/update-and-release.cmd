@echo off
rem Wrapper for update-and-release.ps1
rem Usage:
rem   update-and-release.cmd [major|minor|patch|none] [--publish]
setlocal
chcp 65001 >nul
cd /d "%~dp0.."

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0update-and-release.ps1" %*
exit /b %errorlevel%
