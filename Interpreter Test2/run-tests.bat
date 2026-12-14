@echo off
setlocal
set "ROOT=%~dp0"
set "OUT=%ROOT%out\production\Interpreter Test2"
set "JAVA=java"
if exist "%ROOT%..\oracleJdk-27\bin\java.exe" set "JAVA=%ROOT%..\oracleJdk-27\bin\java.exe"

call "%ROOT%build.bat"
if errorlevel 1 (
  pause
  exit /b 1
)
cd /d "%ROOT%"
"%JAVA%" -cp "%OUT%" RunTests
echo.
pause
