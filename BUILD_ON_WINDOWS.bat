@echo off
cd /d "%~dp0"
call gradlew.bat build
if errorlevel 1 (
  echo.
  echo BUILD FAILED - copy the red error text above and send it back for a fix.
) else (
  echo.
  echo BUILD OK - your mod is in build\libs\pixy-death-body-1.0.0.jar
)
pause
