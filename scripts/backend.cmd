@echo off
rem Starts the backend with Java 21, whatever JAVA_HOME says.
rem   scripts\backend.cmd          start the server, its databases and the sandbox
rem   scripts\backend.cmd test     run the tests (any Maven goal works)
rem Docker Desktop must be open: the server and the tests use PostgreSQL and Redis in Docker.
setlocal
set "JDK21="
for /d %%J in ("%ProgramFiles%\Eclipse Adoptium\jdk-21*" "%ProgramFiles%\Java\jdk-21*") do set "JDK21=%%~J"
if not defined JDK21 (
  echo Java 21 was not found. Install it from https://adoptium.net and try again.
  exit /b 1
)
docker ps >nul 2>nul
if errorlevel 1 (
  echo Docker is not running. Open Docker Desktop, wait until it is ready, and try again.
  exit /b 1
)
set "JAVA_HOME=%JDK21%"
cd /d "%~dp0..\backend"
if not "%~1"=="" goto maven

if not exist "..\infra\.env" (
  echo infra\.env is missing. Copy infra\.env.example to infra\.env and set your own passwords.
  exit /b 1
)
docker compose -f ..\infra\compose.yaml up -d --wait postgres redis
if errorlevel 1 exit /b 1
rem The sandbox starts next to the server. Without it, everything works except running code.
docker compose -f ..\infra\judge0\compose.yaml --env-file ..\infra\.env up -d
if errorlevel 1 echo The sandbox could not be started, so nobody can run code. The message above says why.
call .\mvnw.cmd spring-boot:run
exit /b %errorlevel%

:maven
call .\mvnw.cmd %*
exit /b %errorlevel%
