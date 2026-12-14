@echo off
setlocal
set "ROOT=%~dp0"
set "OUT=%ROOT%out\production\Interpreter Test2"

rem This project needs Java 21 or newer. Use the JDK bundled next to the project
rem (..\oracleJdk-27) when it is there, otherwise the javac on the PATH.
set "JAVAC=javac"
if exist "%ROOT%..\oracleJdk-27\bin\javac.exe" set "JAVAC=%ROOT%..\oracleJdk-27\bin\javac.exe"

echo Compiler:
"%JAVAC%" -version
if errorlevel 1 (
  echo.
  echo No Java compiler found. Install JDK 21 or newer, or keep the oracleJdk-27 folder next to "Interpreter Test2".
  exit /b 1
)

if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"

rem Windows does not expand *.java, so list the source files in a file and pass it with @.
set "SOURCES=%TEMP%\dsl-interpreter-sources.txt"
pushd "%ROOT%src"
dir /b *.java > "%SOURCES%"
"%JAVAC%" -encoding UTF-8 -d "%OUT%" "@%SOURCES%"
set "RESULT=%ERRORLEVEL%"
popd
del "%SOURCES%" 2>nul

if not "%RESULT%"=="0" (
  echo.
  echo Build failed: see the messages above.
  exit /b 1
)
echo Built classes in %OUT%
