@echo off
setlocal
set "ROOT=%~dp0"
set "OUT=%ROOT%out\production\Interpreter Test2"
if not exist "%OUT%\Main.class" (
  echo Classes not found. Running build.bat...
  call "%ROOT%build.bat"
  if errorlevel 1 exit /b 1
)
java -cp "%OUT%" Main
