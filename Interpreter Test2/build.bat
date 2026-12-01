@echo off
setlocal
set "ROOT=%~dp0"
set "OUT=%ROOT%out\production\Interpreter Test2"
if not exist "%OUT%" mkdir "%OUT%"
javac -encoding UTF-8 -d "%OUT%" "%ROOT%src\*.java"
if errorlevel 1 exit /b 1
echo Built classes in %OUT%
