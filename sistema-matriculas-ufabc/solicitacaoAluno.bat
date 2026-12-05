
@echo off
cd /d "%~dp0"

:menu
cls
echo =================================
echo       SOLICITACAO DE MATRICULA
echo =================================
echo.
echo 1 - Enviar solicitacao
echo 2 - Consultar aluno pelo RA
echo 0 - Sair
echo.
set /p opcao=Escolha uma opcao: 

if "%opcao%"=="1" goto solicitar
if "%opcao%"=="2" goto consultar
if "%opcao%"=="0" exit
goto menu

:solicitar
cls
echo ===== NOVA SOLICITACAO =====
echo.
set /p ra=Digite o RA do aluno: 

set "aluno="
for /f "delims=" %%L in ('findstr /b /i /c:"%ra%;" "src\main\resources\alunosMatriculados.txt"') do set "aluno=%%L"

if not defined aluno (
    echo.
    echo Aluno nao encontrado no cadastro.
    pause
    goto menu
)

echo.
set /p disciplinas=Digite os codigos das disciplinas separados por virgula: 

if not defined disciplinas (
    echo.
    echo Nenhuma disciplina informada.
    pause
    goto menu
)

echo.
echo Enviando solicitacao...
call mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.FilaMatriculas -Dexec.args="p %ra%;%disciplinas%"

echo.
pause
goto menu

:consultar
cls
echo ===== CONSULTA DE ALUNO =====
echo.
set /p ra=Digite o RA do aluno: 

set "aluno="
for /f "delims=" %%L in ('findstr /b /i /c:"%ra%;" "src\main\resources\alunosMatriculados.txt"') do set "aluno=%%L"

echo.
if not defined aluno (
    echo Aluno nao encontrado no cadastro.
) else (
    for /f "tokens=1,2 delims=;" %%A in ("%aluno%") do (
        echo RA: %%A
        echo CR: %%B
    )
)

echo.
pause
goto menu
