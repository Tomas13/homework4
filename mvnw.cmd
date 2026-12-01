@REM Minimal Maven Wrapper (script-only) for Windows.
@echo off
setlocal
set "BASEDIR=%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop';" ^
  "$url=((Get-Content '%BASEDIR%.mvn\wrapper\maven-wrapper.properties') -match '^distributionUrl=' -replace '^distributionUrl=','').Trim();" ^
  "$zip=Split-Path $url -Leaf; $name=$zip -replace '-bin.zip$','';" ^
  "$home=Join-Path $env:USERPROFILE ('.m2\wrapper\dists\' + $name);" ^
  "if (-not (Test-Path (Join-Path $home 'bin\mvn.cmd'))) {" ^
  "  $tmp=Join-Path $env:TEMP ([guid]::NewGuid()); New-Item -ItemType Directory $tmp | Out-Null;" ^
  "  Write-Host ('Downloading ' + $url); Invoke-WebRequest $url -OutFile (Join-Path $tmp $zip);" ^
  "  Expand-Archive (Join-Path $tmp $zip) $tmp; New-Item -ItemType Directory -Force (Split-Path $home) | Out-Null;" ^
  "  Move-Item (Join-Path $tmp $name) $home; Remove-Item -Recurse -Force $tmp }"
if errorlevel 1 exit /b 1
for /f "tokens=2 delims==" %%a in ('findstr /b "distributionUrl=" "%BASEDIR%.mvn\wrapper\maven-wrapper.properties"') do set "DIST_URL=%%a"
for %%f in ("%DIST_URL%") do set "DIST_ZIP=%%~nxf"
set "DIST_NAME=%DIST_ZIP:-bin.zip=%"
set "MAVEN_PROJECTBASEDIR=%BASEDIR:~0,-1%"
"%USERPROFILE%\.m2\wrapper\dists\%DIST_NAME%\bin\mvn.cmd" %*
