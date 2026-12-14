@echo off
setlocal
set "ROOT=%~dp0"
set "OUT=%ROOT%out\production\Interpreter Test2"
set "JAVA=java"
if exist "%ROOT%..\oracleJdk-27\bin\java.exe" set "JAVA=%ROOT%..\oracleJdk-27\bin\java.exe"

rem Always rebuild so the window never runs old compiled code (takes a few seconds).
call "%ROOT%build.bat"
if errorlevel 1 (
  pause
  exit /b 1
)
rem Start from this folder so Load example and the Grammar window find their files.
cd /d "%ROOT%"
"%JAVA%" -cp "%OUT%" Main
if errorlevel 1 pause
