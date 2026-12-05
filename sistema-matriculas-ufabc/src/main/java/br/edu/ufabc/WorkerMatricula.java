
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
        BarreiraWorkers barreira = new BarreiraWorkers(totalWorkers);

        AtomicBoolean encerrando = new AtomicBoolean(false);

        Thread threadEleicao = new Thread(() -> {
            try {
                eleicao.participar();
            } catch (Exception e) {
                if (!encerrando.get()) {
                    System.out.println("Erro na eleição: " + e.getMessage());
                }
            }
        });

        threadEleicao.setDaemon(true);

        try {
            disciplinas.inicializar();

            // Registra o worker na eleição antes de iniciar a thread.
            eleicao.iniciarEleicao();
            threadEleicao.start();

            // Aguarda o registro dos três workers e define o líder.
            eleicao.aguardarEleicao(totalWorkers);

            System.out.println(nome + " iniciado.");

            controle.aguardarAbertura();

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
                            ra.trim(), codigo.trim(), ordem
                        );

                        System.out.println(resultado);
                    }
                }

                fila.confirmar();
            }

            System.out.println(nome + " chegou à barreira.");
            barreira.aguardar();

            if (eleicao.isLider()) {
                System.out.println("\nLÍDER: todos os workers terminaram!");
                System.out.println("Resultado final das matrículas:");
                disciplinas.listar();
            }

            barreira.liberar();

            System.out.println(nome + " finalizou.");

        } finally {
            encerrando.set(true);
            barreira.fechar();
            eleicao.fechar();
            disciplinas.fechar();
            fila.fechar();
            controle.fechar();
        }
    }
}
