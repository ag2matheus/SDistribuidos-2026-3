# Definições do Projeto --- Sistema Distribuído de Matrículas

**Documento de decisões iniciais**\
**Status:** regras de negócio e decisões preliminares de arquitetura\
**Objetivo:** registrar as definições acordadas para orientar o projeto,
a implementação, os testes e o relatório.

------------------------------------------------------------------------

## 1. Visão geral da aplicação

A aplicação será um sistema distribuído simplificado de matrícula em
disciplinas. O objetivo é simular solicitações de matrícula de alunos,
processá-las de forma concorrente e manter classificações atualizadas,
utilizando o Apache ZooKeeper para coordenação entre processos.

A aplicação será executada por terminais, sem interface gráfica ou
sistema de autenticação completo.

## 2. Alunos, disciplinas e vagas

-   Haverá **5 alunos** cadastrados previamente.
-   Cada aluno terá um identificador e um **coeficiente de rendimento
    (CR)** definido institucionalmente.
-   O aluno não informa nem escolhe o próprio CR.
-   O CR permanece fixo durante todo o período de matrícula.
-   Haverá duas disciplinas: **A** e **B**.
-   Cada disciplina terá **2 vagas**.
-   Um aluno poderá solicitar A, B ou ambas.
-   Um aluno poderá conseguir vaga nas duas disciplinas.
-   A classificação de cada disciplina será independente.
-   Vagas não preenchidas permanecerão ociosas; não serão transferidas
    para outra disciplina nem haverá uma rodada extra para preenchê-las.

## 3. Identificação dos clientes

-   Cada aluno será representado por um processo/cliente Java
    independente.
-   O cliente receberá o identificador do aluno como argumento na
    inicialização, em uma abordagem semelhante ao argumento `myID`
    utilizado nos exemplos da aula.
-   O identificador será usado para localizar os dados previamente
    cadastrados do aluno, inclusive seu CR.
-   Não será implementado login com senha nem cadastro interativo de
    alunos.

Exemplo ilustrativo:

``` bash
java Cliente aluno01
java Cliente aluno02
```

> Observação: o `myid` usado pelo ZooKeeper para identificar servidores
> de um ensemble é diferente do identificador que usaremos para
> representar os alunos. Aproveitaremos a ideia de passar uma identidade
> ao processo, não necessariamente o mesmo mecanismo ou arquivo.

## 4. Solicitações e classificação

-   O aluno poderá solicitar matrícula em uma ou nas duas disciplinas.
-   Cada aluno poderá ter **uma única solicitação ativa por
    disciplina**.
-   Uma solicitação duplicada para a mesma disciplina será rejeitada.
-   A classificação será ordenada pelo CR, do maior para o menor.
-   Em caso de empate no CR, prevalecerá a solicitação registrada
    primeiro no ZooKeeper.
-   A ordem de desempate não será determinada pela velocidade ou ordem
    de conclusão dos workers.
-   O registro sequencial poderá ser implementado usando nós sequenciais
    (*Sequential znodes*) do ZooKeeper.

### 4.1 Cancelamentos e novas solicitações

-   O aluno poderá cancelar individualmente uma disciplina enquanto o
    período de matrícula estiver aberto.
-   O cancelamento remove o aluno da classificação daquela disciplina.
-   A classificação será recalculada após o processamento do
    cancelamento.
-   O aluno só poderá solicitar novamente a mesma disciplina depois que
    o cancelamento anterior tiver sido processado e confirmado.
-   Uma nova solicitação após cancelamento receberá uma nova prioridade
    sequencial; a prioridade anterior não será preservada.
-   Após o encerramento do período, não serão aceitos novos
    cancelamentos nem novas solicitações.

## 5. Consulta dos resultados

-   A consulta será voluntária e realizada pelo próprio cliente do
    aluno.
-   Não haverá notificações automáticas de alteração.
-   Ao solicitar uma consulta, o cliente aguardará o processamento das
    solicitações que estavam pendentes no momento em que a consulta foi
    iniciada.
-   Solicitações que chegarem depois do início dessa consulta poderão
    pertencer a uma rodada posterior e não precisam bloquear a resposta
    da consulta atual.
-   O aluno receberá somente resultados consolidados, não resultados
    intermediários de operações em andamento.
-   O aluno poderá visualizar:
    -   sua posição em cada disciplina solicitada;
    -   seu próprio CR;
    -   sua situação (dentro das vagas ou lista de espera);
    -   a quantidade de vagas da disciplina.
-   O aluno não poderá visualizar os CRs nem os dados individuais dos
    demais candidatos.

Uma classificação publicada é estável no sentido de representar uma
atualização concluída. Ela ainda poderá mudar após o processamento de
novas solicitações e será atualizada na próxima consulta.

## 6. Processamento distribuído

-   O processamento será automático: a chegada de novas solicitações ou
    cancelamentos disponibiliza tarefas para processamento, sem
    necessidade de comando administrativo para iniciar cada rodada.
-   As solicitações serão divididas em tarefas independentes por
    disciplina.
-   Se um aluno solicitar A e B, o sistema criará uma tarefa para A e
    outra para B.
-   As tarefas poderão ser processadas simultaneamente por workers
    diferentes.
-   Inicialmente, haverá **3 workers**.
-   Os workers poderão processar tarefas de diferentes rodadas
    simultaneamente.
-   Cada rodada deverá possuir um identificador próprio para evitar
    misturar tarefas, estados e resultados de rodadas diferentes.
-   Uma rodada não precisa terminar para que outra comece.
-   A sincronização e a publicação deverão respeitar a identificação da
    rodada e impedir que um resultado antigo sobrescreva um resultado
    mais recente.

## 7. Uso previsto das primitivas do ZooKeeper

  -----------------------------------------------------------------------
  Primitiva                           Responsabilidade planejada
  ----------------------------------- -----------------------------------
  **Queue**                           Organizar e disponibilizar as
                                      tarefas de solicitação e
                                      cancelamento para os workers.

  **Lock**                            Proteger atualizações concorrentes
                                      da classificação de uma disciplina,
                                      evitando alterações conflitantes.

  **Barrier**                         Sincronizar as tarefas necessárias
                                      para consolidar a situação de um
                                      aluno ou os resultados de uma
                                      rodada, sem misturar rodadas
                                      distintas.

  **Leader Election**                 Eleger um worker para coordenar a
                                      consolidação e publicação dos
                                      resultados.
  -----------------------------------------------------------------------

Todos os workers participarão da eleição. Não haverá processos de
coordenador exclusivos.

O worker eleito continuará processando tarefas e também terá a
responsabilidade adicional de coordenar a consolidação e publicação dos
resultados.

## 8. Tratamento de falhas

### 8.1 Falha de worker

-   Se um worker falhar durante o processamento, a tarefa deverá poder
    ser assumida por outro worker.
-   O sistema deverá registrar a identidade e o estado das tarefas.
-   Deverá haver confirmação de conclusão.
-   A recuperação deverá evitar que uma tarefa já aplicada produza
    efeitos duplicados caso o worker falhe antes de confirmar sua
    conclusão.
-   As operações de atualização e consolidação deverão ser projetadas
    para tolerar reexecução quando necessário.

### 8.2 Falha do líder

-   Se o worker líder falhar, o ZooKeeper deverá permitir a eleição
    automática de outro worker.
-   O novo líder assumirá a responsabilidade de coordenação.
-   Se o líder falhar durante a consolidação, o novo líder **reiniciará
    a consolidação desde o início**, em vez de retomar a partir da
    última etapa.
-   Para isso, a consolidação deverá ser idempotente: refazê-la não
    poderá duplicar solicitações, alterar prioridades nem aplicar
    operações antigas novamente.
-   O resultado só deverá ser publicado quando estiver completo.
-   O controle de versão/rodada deverá impedir que um líder antigo ou
    uma consolidação atrasada sobrescreva um resultado mais recente.

## 9. Encerramento do período de matrícula

Quando o administrador encerrar o período:

1.  O sistema bloqueará novas solicitações e cancelamentos.
2.  Todas as tarefas aceitas antes do encerramento continuarão sendo
    processadas.
3.  Todas as rodadas em andamento deverão terminar.
4.  O sistema realizará uma apuração final.
5.  O resultado definitivo será publicado.
6.  Depois da publicação final, a classificação não poderá mais ser
    alterada.

## 10. Decisões de simplicidade e escopo

-   A aplicação será demonstrada por terminais e processos Java
    independentes.
-   O `zkCli.sh` poderá ser usado para inspecionar a estrutura e os
    dados armazenados no ZooKeeper.
-   Os clientes dos alunos não participarão da eleição de líder; somente
    os workers.
-   A quantidade inicial de workers será três.
-   A arquitetura permitirá múltiplas rodadas simultâneas, embora essa
    decisão possa ser revista se a implementação ficar excessivamente
    complexa.
-   Não será construída uma interface gráfica, integração de e-mail ou
    sistema de autenticação completo.

## 11. Pontos técnicos que ainda precisam ser detalhados

As decisões acima definem o comportamento desejado, mas não determinam
sozinhas todos os detalhes de implementação. Na etapa de arquitetura,
será necessário especificar:

1.  A estrutura exata dos nós ZooKeeper para alunos, solicitações,
    tarefas, filas, locks, rodadas, barreiras, eleição e resultados.
2.  Como uma tarefa é reivindicada, confirmada e recuperada após falha
    de worker.
3.  Como garantir que uma solicitação não seja aplicada duas vezes.
4.  Como atribuir e preservar a ordem sequencial de desempate.
5.  Como representar o conjunto de tarefas que pertence a cada rodada.
6.  Como implementar uma barreira associada a uma rodada e aos alunos
    que solicitaram mais de uma disciplina.
7.  Como publicar resultados consistentes e impedir que versões antigas
    sobrescrevam versões novas.
8.  Como o encerramento do período identifica que não existem mais
    tarefas aceitas pendentes.
9.  Como proteger a publicação quando o líder perde a liderança durante
    uma operação (por exemplo, usando versão/época de liderança ou
    mecanismo equivalente).

Esses pontos serão definidos antes ou durante a implementação, com
atenção especial à combinação de múltiplas rodadas simultâneas, Barrier
e recuperação de falhas.

------------------------------------------------------------------------

## 12. Próximas etapas do projeto

1.  Desenhar o fluxo completo de uma solicitação.
2.  Definir a arquitetura dos processos e suas responsabilidades.
3.  Projetar a árvore de nós do ZooKeeper.
4.  Adaptar os exemplos de código das aulas.
5.  Implementar as primitivas integradas à aplicação.
6.  Preparar testes de concorrência, falhas, recuperação, desempate e
    encerramento.
7.  Registrar evidências e elaborar o relatório e a apresentação.

**Este documento registra as decisões atuais.** Caso uma decisão seja
alterada durante o projeto, ela deverá ser atualizada aqui para manter o
documento alinhado com a implementação.
