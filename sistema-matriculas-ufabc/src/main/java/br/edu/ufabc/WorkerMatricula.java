
package br.edu.ufabc;

import java.util.concurrent.atomic.AtomicBoolean;

public class WorkerMatricula {

    public static void main(String[] args) throws Exception {

        String nome = args.length > 0 ? args[0] : "Worker";
        int totalWorkers = Integer.getInteger("workers.total", 3);

        EstadoMatriculas controle = new EstadoMatriculas();
        FilaMatriculas fila = new FilaMatriculas(nome);
        ControleDisciplinas disciplinas = new ControleDisciplinas();
        EleicaoLider eleicao = new EleicaoLider(nome);

        BarreiraWorkers barreira = null;

        AtomicBoolean encerrando = new AtomicBoolean(false);

        Thread threadEleicao = new Thread(() -> {
            try {
                eleicao.participar();

            } catch (Exception e) {
                if (!encerrando.get()) {
                    System.out.println(
                        "Erro na eleição: " + e.getMessage()
                    );
                }
            }
        });

        threadEleicao.setDaemon(true);

        try {
            disciplinas.inicializar();

            // Registra o worker na eleição.
            eleicao.iniciarEleicao();

            // Cria a barreira usando o identificador do worker.
            barreira = new BarreiraWorkers(
                eleicao.obterIdentificador()
            );

            // Inicia o acompanhamento da eleição.
            threadEleicao.start();

            // Aguarda a entrada dos três workers.
            eleicao.aguardarEleicao(totalWorkers);

            System.out.println(nome + " iniciado.");

            // Aguarda a abertura das matrículas.
            controle.aguardarAbertura();

            // Processa as solicitações da fila.
            while (true) {

                String pedido = fila.consumir(controle);

                if (pedido == null) {
                    System.out.println(nome + " terminou os pedidos.");
                    break;
                }

                long ordem = fila.obterOrdemAtual();

                String[] dados = pedido.split(";", 2);

                if (dados.length != 2) {
                    System.out.println("Pedido inválido: " + pedido);

                } else {
                    String ra = dados[0];
                    String[] codigos = dados[1].split(",");

                    System.out.println(nome + " processando RA " + ra);

                    for (String codigo : codigos) {
                        String resultado = disciplinas.matricular(
                            ra.trim(),
                            codigo.trim(),
                            ordem
                        );

                        System.out.println(resultado);
                    }
                }

                fila.confirmar();
            }

            // Todos os workers ativos aguardam na barreira.
            System.out.println(nome + " chegou à barreira.");

            barreira.aguardar();

            // Somente o líder atual publica os resultados.
            if (eleicao.souLiderAtual()) {

                System.out.println();
                System.out.println("========================================");
                System.out.println("     LÍDER: TODOS OS WORKERS TERMINARAM");
                System.out.println("========================================");
                System.out.println();

                System.out.println("Resultado final das matrículas:");

                disciplinas.listar();
            }

            // Libera os workers após a publicação.
            barreira.liberar();

            System.out.println(nome + " finalizou.");

        } finally {
            encerrando.set(true);

            if (barreira != null) {
                barreira.fechar();
            }

            eleicao.fechar();
            disciplinas.fechar();
            fila.fechar();
            controle.fechar();
        }
    }
}
