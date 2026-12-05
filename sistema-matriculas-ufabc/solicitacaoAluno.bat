
@echo off
cd /d "%~dp0"

:menu
cls
echo =================================
echo       SOLICITACAO DE MATRICULA
echo =================================
echo.
echo 1 - Enviar solicitacao
echo 2 - Consultar minhas matriculas
echo 3 - Cancelar inscricao em disciplina
echo 0 - Sair
echo.
set /p opcao=Escolha uma opcao: 

if "%opcao%"=="1" goto solicitar
if "%opcao%"=="2" goto consultar
if "%opcao%"=="3" goto cancelar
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
echo ===== MINHAS MATRICULAS =====
echo.
set /p ra=Digite seu RA: 

set "aluno="
for /f "delims=" %%L in ('findstr /b /i /c:"%ra%;" "src\main\resources\alunosMatriculados.txt"') do set "aluno=%%L"

if not defined aluno (
    echo.
    echo Aluno nao encontrado no cadastro.
    pause
    goto menu
)

echo.
call mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.ControleDisciplinas -Dexec.args="consultar %ra%"
echo.
pause
goto menu

:cancelar
cls
echo ===== CANCELAR INSCRICAO =====
echo.
set /p ra=Digite seu RA: 

set "aluno="
for /f "delims=" %%L in ('findstr /b /i /c:"%ra%;" "src\main\resources\alunosMatriculados.txt"') do set "aluno=%%L"

if not defined aluno (
    echo.
    echo Aluno nao encontrado no cadastro.
    pause
    goto menu
)

echo.
set /p codigo=Digite o codigo da disciplina: 

if not defined codigo (
    echo.
    echo Codigo da disciplina nao informado.
    pause
    goto menu
)

echo.
call mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.ControleDisciplinas -Dexec.args="cancelar %ra% %codigo%"
echo.
pause
goto menu
