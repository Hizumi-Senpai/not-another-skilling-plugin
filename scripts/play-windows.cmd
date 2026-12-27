@echo off
rem Gets the newest Not Another Skilling Plugin and starts a test RuneLite with it.
rem windows-icon.ps1 puts a copy of this next to the plugin's folder, since that folder is replaced here.
title Not Another Skilling Plugin
cd /d "%~dp0"
set "folder=not-another-skilling-plugin-main"

set "JAVA_HOME="
for /d %%J in ("%ProgramFiles%\Eclipse Adoptium\jdk-21*") do set "JAVA_HOME=%%J"
if not defined JAVA_HOME (
	echo Java 21 is missing. Paste this into PowerShell, then try again:
	echo   winget install -e --id EclipseAdoptium.Temurin.21.JDK
	pause
	exit /b 1
)

echo Getting the newest version...
if exist new rmdir /s /q new
mkdir new
curl -fsSL -o new.zip https://github.com/Hizumi-Senpai/not-another-skilling-plugin/archive/refs/heads/main.zip && tar -xf new.zip -C new
if exist "new\%folder%\gradlew.bat" (
	if exist "%folder%" rmdir /s /q "%folder%"
	move "new\%folder%" "%folder%" >nul
) else (
	echo Couldn't get it, so this starts the version you have.
)
if exist new rmdir /s /q new
if exist new.zip del new.zip

echo Starting RuneLite. Leave this window open while you play: closing it closes the game.
cd "%folder%" && call gradlew.bat --quiet run
if errorlevel 1 (
	echo.
	echo Something went wrong. A screenshot of this window helps to find out what.
	pause
)
