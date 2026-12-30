@echo off
setlocal
cd /d "%~dp0"

if "%~1"=="" (set PORT=8080) else (set PORT=%~1)

if not exist build\classes mkdir build\classes
if exist build\sources.txt del build\sources.txt
dir /s /b src\main\java\*.java > build\sources.txt

echo Compiling sources...
javac -encoding UTF-8 -d build\classes @build\sources.txt
if errorlevel 1 (
    echo Compilation failed.
    del build\sources.txt
    exit /b 1
)
del build\sources.txt

echo Starting server on port %PORT% ...
java -cp build\classes com.example.hair.HairAppointmentApplication %PORT%
