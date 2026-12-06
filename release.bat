@echo off
setlocal

echo RadioLocal Packager

rem Usa il primo parametro come versione; se manca, usa quella predefinita.
set "TARGET=release/RadioLocal"
set "VERSION=%~1"
if not defined VERSION set "VERSION=1.1.0"

rem Lavora nella cartella in cui si trova questo file .bat.
cd /d "%~dp0"

rem Elimina dist se esiste, quindi la ricrea.
if exist "release" rmdir /s /q "release"
mkdir "release"
if errorlevel 1 (
    echo Errore: impossibile creare la cartella release.
    exit /b 1
)

mkdir "%TARGET%"
mkdir "%TARGET%/log"
mkdir "%TARGET%/audioRoot"
mkdir "%TARGET%/dist"
mkdir "%TARGET%/audioRoot/downloads"
mkdir "%TARGET%/audioRoot/sample"
mkdir "%TARGET%/resource"

rem Copia i file locali in dist.
copy /y "start.bat" "%TARGET%"
if errorlevel 1 goto :copy_error

copy /y "radio.ico" "%TARGET%"
if errorlevel 1 goto :copy_error

cd target
copy /y "RadioLocal-%VERSION%.jar" "../%TARGET%/dist/"
if errorlevel 1 goto :copy_error
cd /d "%~dp0"

powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "Compress-Archive -Path '%TARGET%' -DestinationPath 'release\RadioLocal-%VERSION%.zip' -Force"

rmdir /s /q "%TARGET%"

if errorlevel 1 (
    echo Errore durante la creazione di dist\target.zip.
    exit /b 1
)

echo Distribuzione versione %VERSION% creata in "%~dp0release".
exit /b 0

:copy_error
echo Errore durante la copia dei file.
exit /b 1
