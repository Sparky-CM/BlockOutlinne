@echo off
cd /d "%~dp0"
call gradlew.bat build
if errorlevel 1 (
  echo BUILD FAILED - copy the errors above and send them to Claude.
) else (
  echo DONE - your mod is build\libs\blockoutline-1.1.0.jar
  explorer build\libs
)
pause
