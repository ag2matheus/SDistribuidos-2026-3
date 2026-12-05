
@echo off
cd /d "%~dp0"

if not exist pom.xml (
    echo ERRO: pasta do projeto nao encontrada.
    pause
    exit /b
)

echo ==========================================
echo TESTE DE 5 SOLICITACOES SIMULTANEAS
echo ==========================================
echo.

start "Aluno-1" /D "%CD%" cmd /k mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.FilaMatriculas "-Dexec.args=p 1;CALC101,SD101"

start "Aluno-2" /D "%CD%" cmd /k mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.FilaMatriculas "-Dexec.args=p 2;PROG101"

start "Aluno-3" /D "%CD%" cmd /k mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.FilaMatriculas "-Dexec.args=p 3;CALC101,PROG101"

start "Aluno-4" /D "%CD%" cmd /k mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.FilaMatriculas "-Dexec.args=p 4;SD101,PROG101"

start "Aluno-5" /D "%CD%" cmd /k mvn -q exec:java -Dexec.mainClass=br.edu.ufabc.FilaMatriculas "-Dexec.args=p 5;CALC101"

echo.
echo Cinco solicitacoes iniciadas.
echo.
pause
