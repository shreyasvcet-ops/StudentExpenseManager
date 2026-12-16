@echo off
setlocal
cd /d "%~dp0"
where javac >nul 2>&1
if errorlevel 1 (
  echo Install JDK 17 or newer and add it to PATH.
  pause
  exit /b 1
)
if not exist bin mkdir bin
javac -encoding UTF-8 -d bin Backend\Expense.java Backend\Main.java
if errorlevel 1 (
  pause
  exit /b 1
)
java -cp bin Main
pause
