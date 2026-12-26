@echo off
cd /d "%~dp0"
javac --release 21 -encoding UTF-8 -cp "lib/*" -d out src\checker\*.java || exit /b 1
java -cp "out;lib/*" checker.Main %*
