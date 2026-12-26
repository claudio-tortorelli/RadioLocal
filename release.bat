@echo off
setlocal

echo RadioLocal Packager

rem Usa il primo parametro come versione; se manca, usa quella predefinita.
set "TARGET=release/RadioLocal"
set "VERSION=%~1"
if not defined VERSION set "VERSION=1.4.0"

echo versione pacchettizzata %VERSION%

rem Lavora nella cartella in cui si trova questo file .bat.
cd /d "%~dp0"

echo elimina dist se esiste, quindi la ricrea.
if exist "release" rmdir /s /q "release"
mkdir "release"
if errorlevel 1 (
    echo Errore: impossibile creare la cartella release.
    exit /b 1
)

echo Crea le cartelle
mkdir "%TARGET%"
mkdir "%TARGET%/log"
mkdir "%TARGET%/audioRoot"
mkdir "%TARGET%/dist"
mkdir "%TARGET%/audioRoot/downloads"
mkdir "%TARGET%/audioRoot/sample"
mkdir "%TARGET%/res"
mkdir "%TARGET%/jre"
mkdir "%TARGET%/splash"
mkdir "%TARGET%/jingle"
mkdir "%TARGET%/tts"
mkdir "%TARGET%/sounds"

echo Copia i file locali in dist.

echo start.bat
copy /y "start.bat" "%TARGET%"
if errorlevel 1 goto :copy_error

echo start.sh
copy /y "start.sh" "%TARGET%"
if errorlevel 1 goto :copy_error

echo main jar
cd target
copy /y "RadioLocal-%VERSION%.jar" "../%TARGET%/dist/RadioLocal.jar"
if errorlevel 1 goto :copy_error
cd /d "%~dp0"

echo copia solo i file .url da resource, incluse le sottocartelle.
if exist "res\" (
    robocopy "res" "%TARGET%\res" "*.url" /S
    if errorlevel 8 goto :copy_error

    robocopy "res" "%TARGET%\res" "help.md" /S
    if errorlevel 8 goto :copy_error

    robocopy "res" "%TARGET%\res" "radio.ico" /S
    if errorlevel 8 goto :copy_error
)

echo copia i sample
if exist "res\sample" (
    robocopy "res\sample" "%TARGET%\audioRoot\sample" "*.*" /S
    if errorlevel 8 goto :copy_error
)

echo copia gli splash screen
if exist "splash\" (
    robocopy "splash" "%TARGET%\splash" "*.jpg" /S
    if errorlevel 8 goto :copy_error

    robocopy "splash" "%TARGET%\splash" "*.jpeg" /S
    if errorlevel 8 goto :copy_error
)

echo copia i jingle
if exist "jingle\" (
    robocopy "jingle" "%TARGET%\jingle" "*.*" /S
    if errorlevel 8 goto :copy_error
)

echo copia i suoni di servizio
robocopy "sounds" "%TARGET%\sounds" "*.wav"
if errorlevel 8 goto :copy_error

echo copia la voce Piper
if exist "tts\" (
    robocopy "tts" "%TARGET%\tts" "*.*" /E
    if errorlevel 8 goto :copy_error
) else (
    echo Attenzione: cartella tts assente, il pacchetto non avra' la voce Piper.
)

echo crea l'archivio zip
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$src = (Resolve-Path '%TARGET%').Path; $zip = (Join-Path (Resolve-Path 'release').Path 'RadioLocal-%VERSION%.zip'); Push-Location $src; try { Compress-Archive -Path '.\*' -DestinationPath $zip -Force } finally { Pop-Location }"
if errorlevel 1 (
    echo Errore durante la creazione del file ZIP.
    exit /b 1
)

echo crea l'archivio tar.gz
tar -czf "release\RadioLocal-%VERSION%.tar.gz" -C "%TARGET%" .
if errorlevel 1 (
    echo Errore durante la creazione del file TAR.GZ.
    exit /b 1
)

echo rimuove la cartella target
rmdir /s /q "%TARGET%"
if errorlevel 1 (
    echo Errore durante la creazione di dist\RadioLocal zip.
    exit /b 1
)

echo Distribuzione versione %VERSION% creata in "%~dp0release".
exit /b 0

:copy_error
echo Errore durante la copia dei file.
exit /b 1
