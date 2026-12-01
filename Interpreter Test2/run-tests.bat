@echo off
setlocal
set "ROOT=%~dp0"
call "%ROOT%build.bat"
if errorlevel 1 exit /b 1
java -cp "%ROOT%out\production\Interpreter Test2" RunTests
