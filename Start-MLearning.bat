@echo off
cd /d "%~dp0"
call mvn -q package
if errorlevel 1 (
  echo Build failed. Check that JDK 17+ and Maven 3.9+ are on your PATH.
  pause
  exit /b 1
)
echo Opening the MLearning Swing desktop window...
java -jar target\mlearning.jar
pause
