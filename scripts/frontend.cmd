@echo off
rem Starts the website. It also installs packages that are new since the last start.
rem   scripts\frontend.cmd             start the website
rem   scripts\frontend.cmd run test    run the tests (any npm command works)
setlocal
cd /d "%~dp0..\frontend"
call npm install --no-audit --no-fund --loglevel=error
if errorlevel 1 exit /b 1
if "%~1"=="" (
  call npm run dev
) else (
  call npm %*
)
