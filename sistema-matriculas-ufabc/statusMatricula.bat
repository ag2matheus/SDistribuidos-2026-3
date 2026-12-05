
@echo off
cd /d "%~dp0"

:menu
cls
echo ================================
echo      CONTROLE DE MATRICULAS
echo ================================
echo.
echo 1 - Consultar estado
echo 2 - Abrir matriculas
echo 3 - Encerrar matriculas
echo 4 - Reiniciar sistema
echo 5 - Consultar classificacao completa
echo 0 - Sair
echo.
set /p opcao=Escolha uma opcao: 

if "%opcao%"=="1" set comando=status
if "%opcao%"=="2" set comando=iniciar
if "%opcao%"=="3" set comando=encerrar
if "%opcao%"=="4" set comando=reiniciar
if "%opcao%"=="5" goto classificacao
if "%opcao%"=="0" exit

if not defined comando goto menu

echo.
call mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.EstadoMatriculas -Dexec.args="%comando%"
set comando=

echo.
pause
goto menu

:classificacao
cls
echo ===== CLASSIFICACAO COMPLETA =====
echo.
call mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.ControleDisciplinas -Dexec.args="listar"
echo.
pause
goto menu
