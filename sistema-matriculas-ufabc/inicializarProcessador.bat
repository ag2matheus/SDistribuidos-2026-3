@echo off
cd /d "%~dp0"

if "%~1"=="" (
    echo.
    echo Informe o nome do worker.
    echo Exemplo: inicializarProcessador.bat worker-1
    echo.
    pause
    exit /b
)

echo Iniciando %~1...
echo.

mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.WorkerMatricula -Dexec.args="%~1"

pause
