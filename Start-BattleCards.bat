@echo off
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  if not defined JAVA_HOME (
    echo Instaliraj JDK 21 i postavi JAVA_HOME ili koristi IntelliJ IDEA.
    pause
    exit /b 1
  )
)
echo PostgreSQL mora biti pokrenut i baza battlecards kreirana.
echo Za drugacije podatke konekcije postavi DB_URL, DB_USER i DB_PASSWORD.
echo Maven Wrapper automatski preuzima Maven pri prvom pokretanju.
call "%~dp0mvnw.cmd" spring-boot:run
pause
