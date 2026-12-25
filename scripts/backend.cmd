@echo off
rem Starts the backend with Java 21, whatever JAVA_HOME says.
rem   scripts\backend.cmd          start the server
rem   scripts\backend.cmd test     run the tests (any Maven goal works)
setlocal
set "JDK21="
for /d %%J in ("%ProgramFiles%\Eclipse Adoptium\jdk-21*" "%ProgramFiles%\Java\jdk-21*") do set "JDK21=%%~J"
if not defined JDK21 (
  echo Java 21 was not found. Install it from https://adoptium.net and try again.
  exit /b 1
)
set "JAVA_HOME=%JDK21%"
cd /d "%~dp0..\backend"
if "%~1"=="" (
  call .\mvnw.cmd spring-boot:run
) else (
  call .\mvnw.cmd %*
)
