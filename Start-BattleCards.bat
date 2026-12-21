@echo off
cd /d "%~dp0"
where mvn >nul 2>nul
if errorlevel 1 (
  echo Maven nije instaliran globalno.
  echo Otvori pom.xml u IntelliJ IDEA, postavi JDK 21 i pokreni BattleCardsApplication.
  pause
  exit /b 1
)
echo PostgreSQL mora biti pokrenut i baza battlecards kreirana.
echo U application.properties provjeri korisnika i lozinku baze.
call mvn spring-boot:run
pause
