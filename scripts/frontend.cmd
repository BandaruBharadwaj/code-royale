@echo off
rem Starts the website. The first start also installs its packages.
rem   scripts\frontend.cmd             start the website
rem   scripts\frontend.cmd run test    run the tests (any npm command works)
setlocal
cd /d "%~dp0..\frontend"
if not exist node_modules call npm ci
if errorlevel 1 exit /b 1
if "%~1"=="" (
  call npm run dev
) else (
  call npm %*
)
