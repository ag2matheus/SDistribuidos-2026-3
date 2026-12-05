@echo off
cd /d "%~dp0"

echo ==========================================
echo   TESTE DE INICIALIZACAO DE 3 WORKERS
echo ==========================================
echo.

echo Iniciando worker-1...
start "worker-1" cmd /k "cd /d ""%~dp0"" && mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.WorkerMatricula -Dexec.args=worker-1"

echo Iniciando worker-2...
start "worker-2" cmd /k "cd /d ""%~dp0"" && mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.WorkerMatricula -Dexec.args=worker-2"

echo Iniciando worker-3...
start "worker-3" cmd /k "cd /d ""%~dp0"" && mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.WorkerMatricula -Dexec.args=worker-3"

echo.
echo Os tres workers foram iniciados.
echo Verifique as tres janelas abertas.
echo.
pause
