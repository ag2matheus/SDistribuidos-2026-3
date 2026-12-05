# Sistema Distribuído de Matrículas — UFABC

## 1. Contexto do projeto

O projeto consiste em uma simulação de um sistema distribuído de matrículas universitárias, utilizando Java e Apache ZooKeeper para coordenar diferentes processos que trabalham simultaneamente.

O cenário simula o período de matrículas da UFABC, no qual alunos solicitam vagas em disciplinas. Cada disciplina possui uma quantidade limitada de vagas, e a classificação dos candidatos é realizada com base no Coeficiente de Rendimento (CR), em ordem decrescente. Em caso de empate, é considerada a ordem de chegada da solicitação.

O sistema utiliza múltiplos processos chamados *workers*, responsáveis por consumir e processar as solicitações dos alunos. Esses processos podem executar simultaneamente e são coordenados pelo ZooKeeper, que permite controlar o acesso aos recursos compartilhados, recuperar solicitações após falhas e organizar o encerramento das matrículas.

A implementação utiliza quatro primitivas de sincronização e coordenação: **Fila, Lock, Eleição de Líder e Barreira**.

## 2. Primitivas utilizadas

### 2.1. Fila (Queue)

A fila é utilizada para armazenar as solicitações de matrícula enviadas pelos alunos.

Quando uma solicitação é recebida, ela é registrada no ZooKeeper como um nó persistente e sequencial. Os workers consultam essa fila e retiram as solicitações para processamento.

Cada worker cria uma reserva temporária para indicar que está processando determinada solicitação. Caso o processo falhe, essa reserva desaparece com a sessão do ZooKeeper, permitindo que outro worker recupere a solicitação, que permanece na fila até sua confirmação.

Após concluir o processamento, o worker confirma a solicitação e ela é removida da fila.

**Onde é utilizada:** classe `FilaMatriculas.java`.

### 2.2. Lock

O Lock é utilizado para garantir exclusão mútua durante o processamento de solicitações referentes à mesma disciplina.

Como diferentes workers podem receber solicitações simultaneamente para uma mesma disciplina, é necessário impedir que dois processos alterem sua classificação ao mesmo tempo.

Cada worker solicita um Lock associado à disciplina. Apenas o processo que obtiver a primeira posição na sequência de Locks poderá executar a operação. Ao terminar, ele libera o Lock, permitindo que o próximo processo prossiga.

Dessa forma, evitamos conflitos durante o registro dos candidatos e a atualização da classificação.

**Onde é utilizado:** classe `ControleDisciplinas.java`, no processamento e cancelamento de inscrições.

### 2.3. Eleição de Líder (Leader Election)

A eleição de líder é utilizada para escolher um worker responsável pela coordenação do encerramento das matrículas e pela publicação dos resultados finais.

Os workers participam de uma eleição utilizando nós temporários e sequenciais no ZooKeeper. O primeiro da sequência assume a liderança.

Caso o líder seja encerrado ou sua conexão com o ZooKeeper seja perdida, seu registro temporário desaparece. Os demais workers identificam essa alteração e um novo líder assume a responsabilidade.

**Onde é utilizada:** classe `EleicaoLider.java`, integrada ao `WorkerMatricula.java`.

### 2.4. Barreira (Barrier)

A barreira é utilizada durante o encerramento das matrículas.

Após terminar o processamento das solicitações, cada worker registra sua chegada e aguarda os demais processos ativos.

Quando todos os workers que continuam registrados na eleição chegam à barreira, o líder pode reunir e publicar a classificação final.

Após a publicação, o líder libera a barreira, permitindo que os demais workers encerrem sua execução.

A barreira considera os workers ativos, evitando depender obrigatoriamente de processos que já falharam.

**Onde é utilizada:** classe `BarreiraWorkers.java`, integrada ao `WorkerMatricula.java`.

## 3. Organização do sistema

As principais classes do projeto são:

| Classe | Responsabilidade |
|---|---|
| `WorkerMatricula.java` | Executa os workers e coordena o processamento das solicitações. |
| `FilaMatriculas.java` | Recebe, organiza e distribui as solicitações entre os workers. |
| `ControleDisciplinas.java` | Controla inscrições, Locks, classificação por CR e cancelamentos. |
| `EleicaoLider.java` | Gerencia a eleição e a recuperação da liderança. |
| `BarreiraWorkers.java` | Sincroniza os workers durante o encerramento. |
| `EstadoMatriculas.java` | Controla os estados do período de matrículas. |
| `CatalogoDisciplinas.java` | Carrega as disciplinas, seus nomes e suas capacidades. |
| `ConfiguracaoZooKeeper.java` | Define o endereço de conexão com o ZooKeeper. |

Os arquivos de recursos utilizados são:

- `alunosMatriculados.txt`: contém os RAs e CRs dos alunos cadastrados.
- `disciplinasOfertadas.txt`: contém os códigos, nomes e quantidades de vagas das disciplinas.

## 4. Como executar o projeto

### 4.1. Pré-requisitos

Antes de executar o sistema, é necessário possuir:

- Java JDK 17 ou superior.
- Apache Maven.
- Apache ZooKeeper 3.9.7.
- Servidor ZooKeeper em execução e acessível pelos processos.

O endereço padrão configurado no projeto é `127.0.0.1:2181`.

O endereço pode ser alterado pela propriedade `zookeeper.server` ou pela variável de ambiente `ZOOKEEPER_SERVER`.

### 4.2. Preparação

1. Inicie o servidor Apache ZooKeeper.
2. Abra um Prompt de Comando (CMD).
3. Entre na pasta `sistema-matriculas-ufabc`.
4. Execute a compilação:

```cmd
mvn clean compile
```

Aguarde a mensagem `BUILD SUCCESS`.

### 4.3. Inicialização dos workers

Para iniciar os três workers simultaneamente, execute:

```cmd
testSimultaneasInicializacoesProcessadores.bat
```

O BAT abre três janelas de CMD, uma para cada worker:

- worker-1
- worker-2
- worker-3

Os processos entram na eleição, aguardam a definição do líder e permanecem disponíveis até a abertura do período de matrículas.

Também é possível iniciar um worker individualmente:

```cmd
inicializarProcessador.bat worker-1
```

Nesse caso, o comando pode ser executado novamente em outras janelas, utilizando nomes diferentes para os demais workers.

### 4.4. Controle do período de matrículas

Execute:

```cmd
statusMatricula.bat
```

O BAT apresenta um menu com as seguintes opções:

| Opção | Função |
|---|---|
| 1 | Consulta o estado atual das matrículas. |
| 2 | Abre o período de matrículas. |
| 3 | Encerra o período de matrículas. |
| 4 | Reinicia o sistema para uma nova simulação. |
| 5 | Consulta a classificação completa de todas as disciplinas. |
| 0 | Sai do menu. |

O período possui três estados:

- `AGUARDANDO`: os workers aguardam a abertura das matrículas.
- `ABERTO`: os alunos podem enviar e cancelar inscrições.
- `ENCERRANDO`: novas solicitações são bloqueadas e os workers concluem os pedidos pendentes.

Ao encerrar o período, os workers terminam o processamento, chegam à barreira e o líder publica os resultados finais.

### 4.5. Solicitações dos alunos

Execute:

```cmd
solicitacaoAluno.bat
```

O BAT disponibiliza um menu com três operações:

**1 — Enviar solicitação**

O aluno informa seu RA e os códigos das disciplinas desejadas, separados por vírgula.

Exemplo:

```text
RA: 1
Disciplinas: CALC101,SD101
```

O sistema verifica se o aluno está cadastrado e envia a solicitação para a fila.

**2 — Consultar minhas matrículas**

O aluno informa seu RA e consulta suas inscrições, incluindo a situação em cada disciplina e sua posição na classificação.

**3 — Cancelar inscrição em disciplina**

O aluno informa seu RA e o código da disciplina para cancelar uma inscrição.

O cancelamento pode ser realizado enquanto o período estiver aberto. A classificação é atualizada automaticamente após a remoção do candidato.

### 4.6. Teste de solicitações simultâneas

Para executar um teste automatizado com cinco solicitações simultâneas, utilize:

```cmd
testSimultaneasSolicitacoesMatricula.bat
```

O BAT abre cinco janelas, cada uma enviando uma solicitação diferente para a fila.

Esse teste permite observar o processamento concorrente pelos workers, a utilização dos Locks e a organização das solicitações.

**Importante:** execute esse teste com os workers ativos e o período de matrículas aberto.

## 5. Fluxo geral de execução

O funcionamento do sistema segue esta sequência:

1. O servidor ZooKeeper é iniciado.
2. Os workers são inicializados e participam da eleição de líder.
3. O líder é escolhido entre os processos ativos.
4. Os workers aguardam a abertura das matrículas.
5. Os alunos enviam suas solicitações, que são armazenadas na fila.
6. Os workers consomem e processam as solicitações, utilizando Locks para evitar conflitos por disciplina.
7. O administrador encerra o período de matrículas.
8. Os workers concluem os pedidos pendentes e chegam à barreira.
9. O líder reúne e publica a classificação final.
10. A barreira é liberada e os workers encerram suas execuções.

## 6. Considerações finais

O projeto demonstra a aplicação de conceitos de Sistemas Distribuídos utilizando Apache ZooKeeper para coordenar processos independentes.

As quatro primitivas implementadas permitem organizar o processamento concorrente, controlar o acesso aos recursos compartilhados, eleger um coordenador e sincronizar o encerramento das operações.

A recuperação de solicitações após falhas de workers e a eleição de um novo líder também permitem demonstrar mecanismos de tolerância a falhas em um ambiente distribuído simulado.