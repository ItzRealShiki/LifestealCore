@echo off
setlocal
for %%I in ("%~dp0..\..") do set "SERVER_ROOT=%%~fI"
set "SCRIPT=%~dp0reset-all-worlds-once.ps1"

if not exist "%SERVER_ROOT%\server.properties" (
  echo ERROR: server.properties not found. This file must be inside plugins\RaftSurvival.
  pause
  exit /b 1
)

if exist "%~dp0all-worlds-reset-0.4.0.done" (
  echo The one-time full world reset has already been completed.
  echo No files were changed.
  pause
  exit /b 0
)

if not exist "%SCRIPT%" (
  echo ERROR: reset-all-worlds-once.ps1 is missing.
  pause
  exit /b 1
)

echo.
echo ============================================================
echo              RAFTSURVIVAL - ONE-TIME WORLD RESET
echo ============================================================
echo This will delete EVERY folder under the server directory
echo that contains a Minecraft level.dat file.
echo This includes the main world, Nether, End and extra worlds
echo created by other plugins or multiworld managers.
echo.
echo It does NOT delete plugins, configs, server.properties,
echo permissions, logs or other ordinary server files.
echo.
echo IMPORTANT: The Paper server MUST be fully stopped first.
echo Make a complete server backup before continuing.
echo ============================================================
echo.
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT%" -ServerRoot "%SERVER_ROOT%"
if errorlevel 1 (
  echo.
  echo RESET FAILED. Read the error above. No success marker was written.
) else (
  echo.
  echo RESET COMPLETE. Start Paper again to regenerate its worlds.
)
pause
endlocal
