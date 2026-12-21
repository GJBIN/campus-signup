@echo off
setlocal
cd /d "%~dp0"
where java.exe >nul 2>&1
if errorlevel 1 (
  echo Java 17 or later is required.
  pause
  exit /b 1
)
set "APP=dist\campus-signup.jar"
if exist "target\campus-signup.jar" set "APP=target\campus-signup.jar"
if not exist "%APP%" (
  echo Build the project with mvnw.cmd package first.
  pause
  exit /b 1
)
echo Campus Signup - http://127.0.0.1:18080/
echo Close this window or press Ctrl+C to stop. Demo data resets on restart.
set "PORT=18080"
set "BIND_ADDRESS=127.0.0.1"
set "SPRING_PROFILES_ACTIVE=demo"
set "SEED_DEMO=true"
start "" /b powershell.exe -NoProfile -WindowStyle Hidden -Command "for ($i=0;$i -lt 45;$i++){try{$r=Invoke-RestMethod -Uri 'http://127.0.0.1:18080/api/activities?size=1' -TimeoutSec 2; if($r.total -gt 0){Start-Process 'http://127.0.0.1:18080/'; break}}catch{}; Start-Sleep -Seconds 1}"
java -jar "%APP%"
if errorlevel 1 pause
