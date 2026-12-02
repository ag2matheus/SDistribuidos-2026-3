

\# Propostas de Projeto - Sistemas Distribuídos



\## 1. Sistema Distribuído de Biblioteca



Uma aplicação para gerenciamento de empréstimos em uma biblioteca com quatro atendentes trabalhando simultaneamente. Os atendentes recebem solicitações de alunos, consultam o estoque e registram empréstimos e devoluções. O sistema precisa evitar conflitos, como dois atendentes emprestarem o mesmo exemplar.



\## 2. Sistema Distribuído de Matrículas



Uma aplicação inspirada no processo de matrícula da UFABC, na qual os alunos solicitam vagas em diferentes disciplinas e acompanham suas posições nas classificações durante o período de matrícula. O sistema processa solicitações simultaneamente, disponibiliza atualizações individuais e consolidadas e, ao final do período, publica os resultados oficiais.



\## 3. Utilização das primitivas do ZooKeeper



| Primitiva | Biblioteca | Sistema de matrícula |

|---|---|---|

| \*\*Queue\*\* | Organiza solicitações de empréstimo e distribui tarefas aos atendentes. | Recebe solicitações dos alunos e distribui tarefas aos processos consumidores. |

| \*\*Lock\*\* | Impede que dois atendentes emprestem simultaneamente o mesmo exemplar. | Evita alterações conflitantes na classificação de uma mesma disciplina. |

| \*\*Barrier\*\* | Aguarda os setores concluírem uma etapa antes de liberar uma remessa. | Aguarda as disciplinas solicitadas por um aluno concluírem uma rodada antes de atualizar sua situação consolidada. |

| \*\*Leader Election\*\* | Escolhe um coordenador ativo para operações gerais da biblioteca. | Escolhe o coordenador responsável pela consolidação e publicação das situações dos alunos. |



\## 4. Objetivo



Demonstrar a aplicação prática das quatro primitivas do ZooKeeper, explorando concorrência, sincronização, compartilhamento de recursos e tolerância a falhas.



