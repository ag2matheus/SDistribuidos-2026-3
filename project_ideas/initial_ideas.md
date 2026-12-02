
# Propostas de Projeto - Sistemas Distribu¡dos

## 1. Sistema Distribu¡do de Biblioteca

Uma aplica‡Æo para gerenciamento de empr‚stimos em uma biblioteca com quatro atendentes trabalhando simultaneamente. Os atendentes recebem solicita‡äes de alunos, consultam o estoque e registram empr‚stimos e devolu‡äes. O sistema precisa evitar conflitos, como dois atendentes emprestarem o mesmo exemplar.

## 2. Sistema Distribu¡do de Matr¡culas

Uma aplica‡Æo inspirada no processo de matr¡cula da UFABC, na qual alunos solicitam vagas em diferentes disciplinas e acompanham suas posi‡äes nas classifica‡äes durante o per¡odo de matr¡cula. O sistema processa solicita‡äes simultaneamente, disponibiliza atualiza‡äes individuais e consolidadas e, ao final do per¡odo, publica os resultados oficiais.

## 3. Utiliza‡Æo das primitivas do ZooKeeper

| Primitiva | Biblioteca | Sistema de matr¡cula |
|---|---|---|
| **Queue** | Organiza solicita‡äes de empr‚stimo e distribui tarefas aos atendentes. | Recebe solicita‡äes dos alunos e distribui tarefas aos processos consumidores. |
| **Lock** | Impede que dois atendentes emprestem simultaneamente o mesmo exemplar. | Evita altera‡äes conflitantes na classifica‡Æo de uma mesma disciplina. |
| **Barrier** | Aguarda os setores conclu¡rem uma etapa antes de liberar uma remessa. | Aguarda as disciplinas solicitadas por um aluno conclu¡rem uma rodada antes de atualizar sua situa‡Æo consolidada. |
| **Leader Election** | Escolhe um coordenador ativo para opera‡äes gerais da biblioteca. | Escolhe o coordenador respons vel pela consolida‡Æo e publica‡Æo das situa‡äes dos alunos. |

## 4. Objetivo

Demonstrar a aplica‡Æo pr tica das quatro primitivas do ZooKeeper, explorando concorrˆncia, sincroniza‡Æo, compartilhamento de recursos e tolerƒncia a falhas.


Demonstrar a aplica‡Æo pr tica das quatro primitivas do ZooKeeper, explorando concorrˆncia, sincroniza‡Æo, compartilhamento de recursos e tolerƒncia a falhas.
type project_ideas\initial_ideas.md
